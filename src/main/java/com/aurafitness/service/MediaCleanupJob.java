package com.aurafitness.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

@Component
public class MediaCleanupJob {
    private final PlatformStore store;
    private final Path root;
    public MediaCleanupJob(PlatformStore store,@Value("${media.private-directory:./data/private-media}") String root) {
        this.store=store; this.root=Path.of(root).toAbsolutePath().normalize();
    }
    @Scheduled(cron="0 15 3 * * *",zone="UTC")
    public void cleanup() {
        Instant now=store.now();
        for(Map<String,Object> asset:store.rows("SELECT id,object_key,status FROM media_assets WHERE (status IN ('INTENT','UPLOADED') AND created_at<?) OR (status='DELETED' AND deleted_at<?) OR status IN ('EXPIRED','PURGED')",now.minus(1,ChronoUnit.DAYS),now.minus(30,ChronoUnit.DAYS))) {
            String previous=String.valueOf(asset.get("status")); String next=previous.equals("DELETED")||previous.equals("PURGED")?"PURGED":"EXPIRED";
            int updated=store.db.update("UPDATE media_assets SET status=? WHERE id=? AND status=?",next,asset.get("id"),previous);
            if(updated==0) continue;
            Path path=root.resolve(String.valueOf(asset.get("object_key"))).normalize();
            if(path.startsWith(root)) try { Files.deleteIfExists(path); } catch(IOException ignored) { /* A later cleanup run can retry. */ }
        }
    }
}
