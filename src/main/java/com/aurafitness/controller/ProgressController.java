package com.aurafitness.controller;

import com.aurafitness.service.PlatformStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class ProgressController {
    private final PlatformStore s;
    private final Path storage;
    public ProgressController(PlatformStore s,@Value("${media.private-directory:./data/private-media}") String storage) { this.s=s; this.storage=Path.of(storage).toAbsolutePath().normalize(); }
    private LocalDate date(Object value) { try { return LocalDate.parse(String.valueOf(value)); } catch(Exception e) { throw s.bad("Valid ISO date required"); } }

    @PostMapping("/me/measurements") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> measurement(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt),id=s.id(); String type=s.required(b,"type"),unit=s.required(b,"unit"); Number value=s.number(b,"value",true);
        UUID supersedes=b.get("supersedesId")==null?null:s.uid(b.get("supersedesId"));
        if(supersedes!=null) { Map<String,Object> old=s.one("SELECT * FROM body_measurements WHERE id=?",supersedes); s.owner(actor,s.uid(old,"client_account_id")); if(!type.equals(old.get("type"))||!unit.equals(old.get("unit"))) throw s.bad("Correction must use same type and unit"); }
        s.db.update("INSERT INTO body_measurements(id,client_account_id,measured_on,type,measured_value,unit,source_type,supersedes_id,recorded_at) VALUES(?,?,?,?,?,?,?,?,?)",id,actor,date(b.get("measuredOn")),type,value,unit,"MANUAL",supersedes,s.now());
        s.audit(actor,"CREATE","BODY_MEASUREMENT",id);
        return s.one("SELECT * FROM body_measurements WHERE id=?",id);
    }
    @GetMapping("/me/measurements") public List<Map<String,Object>> measurements(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="50") int limit) { return measurements(s.actor(jwt),limit); }
    @GetMapping("/clients/{clientId}/measurements") public List<Map<String,Object>> clientMeasurements(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@RequestParam(defaultValue="50") int limit) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"progress:read");
        if(limit<1||limit>100) throw s.bad("limit must be 1-100");
        return s.rows("SELECT * FROM body_measurements WHERE client_account_id=? AND recorded_at>=? ORDER BY measured_on DESC,recorded_at DESC LIMIT ?",clientId,s.historySince(grant),limit);
    }
    private List<Map<String,Object>> measurements(UUID client,int limit) { if(limit<1||limit>100) throw s.bad("limit must be 1-100"); return s.rows("SELECT * FROM body_measurements WHERE client_account_id=? ORDER BY measured_on DESC,recorded_at DESC LIMIT ?",client,limit); }

    @PostMapping("/me/media/upload-intents") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> intent(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Object> b) {
        UUID actor=s.actor(jwt),id=s.id(); String type=s.required(b,"mediaType"); long size=s.number(b,"sizeBytes",true).longValue();
        if(!Set.of("image/jpeg","image/png","image/webp").contains(type)) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Unsupported image type");
        if(size>10_000_000) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Image exceeds 10 MB");
        String key=actor+"/"+id;
        s.db.update("INSERT INTO media_assets(id,client_account_id,object_key,media_type,status,size_bytes,created_at) VALUES(?,?,?,?,?,?,?)",id,actor,key,type,"INTENT",size,s.now());
        return Map.of("id",id,"status","INTENT","uploadUrl","/api/v1/me/media/"+id+"/content");
    }
    @PutMapping(path="/me/media/{id}/content",consumes={"image/jpeg","image/png","image/webp"})
    public Map<String,Object> upload(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody byte[] bytes,@RequestHeader("Content-Type") String type) throws IOException {
        UUID actor=s.actor(jwt); Map<String,Object> asset=asset(id); s.owner(actor,s.uid(asset,"client_account_id"));
        if(!"INTENT".equals(asset.get("status"))) throw s.conflict("Upload intent is no longer open");
        if(bytes.length!=((Number)asset.get("size_bytes")).longValue()||bytes.length>10_000_000) throw s.bad("Image size differs from intent");
        String mediaType=MediaType.parseMediaType(type).removeQualityValue().toString().split(";")[0];
        if(!mediaType.equals(asset.get("media_type"))||!magic(bytes,mediaType)) throw s.bad("Image content does not match mediaType");
        Files.createDirectories(storage.resolve(actor.toString()));
        Path target=storage.resolve(actor.toString()).resolve(id.toString()); Files.write(target,bytes,StandardOpenOption.CREATE_NEW);
        s.db.update("UPDATE media_assets SET status='UPLOADED',sha256=? WHERE id=?",sha(bytes),id);
        return Map.of("id",id,"status","UPLOADED");
    }
    @PostMapping("/me/media/{id}/finalize") @org.springframework.transaction.annotation.Transactional
    public Map<String,Object> finalizePhoto(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@RequestBody Map<String,Object> b) throws IOException {
        UUID actor=s.actor(jwt); Map<String,Object> asset=asset(id); s.owner(actor,s.uid(asset,"client_account_id"));
        if(!"UPLOADED".equals(asset.get("status"))) throw s.conflict("Image has not been uploaded");
        Path path=path(asset); if(!Files.isRegularFile(path)||Files.size(path)!=((Number)asset.get("size_bytes")).longValue()) throw s.conflict("Uploaded object is missing or changed");
        byte[] bytes=Files.readAllBytes(path); if(!sha(bytes).equals(asset.get("sha256"))||!magic(bytes,String.valueOf(asset.get("media_type")))) throw s.conflict("Uploaded image failed validation");
        UUID photo=s.id(); s.db.update("INSERT INTO progress_photos(id,client_account_id,asset_id,taken_on,note) VALUES(?,?,?,?,?)",photo,actor,id,date(b.get("takenOn")),b.get("note"));
        s.db.update("UPDATE media_assets SET status='READY' WHERE id=?",id);
        s.audit(actor,"FINALIZE","PROGRESS_PHOTO",photo); return s.one("SELECT * FROM progress_photos WHERE id=?",photo);
    }
    @GetMapping("/me/progress-photos") public List<Map<String,Object>> photos(@AuthenticationPrincipal Jwt jwt) { return photos(s.actor(jwt)); }
    @DeleteMapping("/me/progress-photos/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        UUID actor=s.actor(jwt);
        Map<String,Object> photo=s.one("SELECT p.asset_id,m.status FROM progress_photos p JOIN media_assets m ON m.id=p.asset_id WHERE p.id=? AND p.client_account_id=?",id,actor);
        if(!"READY".equals(photo.get("status"))) throw s.conflict("Photo is not ready");
        s.db.update("UPDATE media_assets SET status='DELETED',deleted_at=? WHERE id=?",s.now(),photo.get("asset_id"));
        s.audit(actor,"DELETE","PROGRESS_PHOTO",id);
    }
    @GetMapping("/clients/{clientId}/progress-photos") public List<Map<String,Object>> clientPhotos(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"photos:read");
        return s.rows("SELECT p.* FROM progress_photos p JOIN media_assets m ON m.id=p.asset_id WHERE p.client_account_id=? AND m.status='READY' AND m.created_at>=? ORDER BY p.taken_on DESC LIMIT 100",clientId,s.historySince(grant));
    }
    private List<Map<String,Object>> photos(UUID client) { return s.rows("SELECT p.* FROM progress_photos p JOIN media_assets m ON m.id=p.asset_id WHERE p.client_account_id=? AND m.status='READY' ORDER BY p.taken_on DESC LIMIT 100",client); }
    @GetMapping("/me/progress-photos/{id}/download") public ResponseEntity<FileSystemResource> ownDownload(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) { return download(s.actor(jwt),id,false); }
    @GetMapping("/clients/{clientId}/progress-photos/{id}/download") public ResponseEntity<FileSystemResource> trainerDownload(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID clientId,@PathVariable UUID id) {
        Map<String,Object> grant=s.grant(s.actor(jwt),clientId,"photos:read");
        Map<String,Object> photo=s.one("SELECT m.created_at FROM progress_photos p JOIN media_assets m ON m.id=p.asset_id WHERE p.id=? AND p.client_account_id=?",id,clientId);
        if(s.instant(photo.get("created_at")).isBefore(s.historySince(grant))) throw new com.aurafitness.exception.CoachingException(HttpStatus.NOT_FOUND,"NOT_FOUND","Resource not found");
        return download(clientId,id,true);
    }
    private ResponseEntity<FileSystemResource> download(UUID client,UUID id,boolean trainer) {
        Map<String,Object> photo=s.one("SELECT p.*,m.object_key,m.media_type,m.status FROM progress_photos p JOIN media_assets m ON m.id=p.asset_id WHERE p.id=? AND p.client_account_id=?",id,client);
        if(!"READY".equals(photo.get("status"))) throw s.conflict("Photo is not ready");
        Path path=path(photo); if(!Files.isRegularFile(path)) throw s.conflict("Photo file is unavailable");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(String.valueOf(photo.get("media_type")))).cacheControl(CacheControl.noStore()).body(new FileSystemResource(path));
    }
    private Map<String,Object> asset(UUID id) { return s.one("SELECT * FROM media_assets WHERE id=?",id); }
    private Path path(Map<String,Object> asset) { Path result=storage.resolve(String.valueOf(asset.get("object_key"))).normalize(); if(!result.startsWith(storage)) throw s.bad("Invalid object key"); return result; }
    private String sha(byte[] bytes) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); } catch(Exception e) { throw new IllegalStateException(e); } }
    private boolean magic(byte[] b,String t) {
        if("image/jpeg".equals(t)) return b.length>3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255;
        if("image/png".equals(t)) return b.length>8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71;
        return b.length>12&&new String(b,0,4).equals("RIFF")&&new String(b,8,4).equals("WEBP");
    }
}
