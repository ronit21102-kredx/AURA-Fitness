package com.aurafitness.controller;

import com.aurafitness.dto.LoginResponse;
import com.aurafitness.service.PlatformStore;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class DemoAuthController {
    private final PlatformStore store;
    private final JwtEncoder encoder;
    private final boolean enabled;
    private final String clientEmail;
    private final String trainerEmail;

    public DemoAuthController(PlatformStore store, JwtEncoder encoder,
                              @Value("${AURA_DEMO_ENABLED:false}") boolean enabled,
                              @Value("${AURA_DEMO_CLIENT_EMAIL:}") String clientEmail,
                              @Value("${AURA_DEMO_TRAINER_EMAIL:}") String trainerEmail) {
        this.store = store;
        this.encoder = encoder;
        this.enabled = enabled;
        this.clientEmail = clientEmail;
        this.trainerEmail = trainerEmail;
    }

    @Hidden
    @PostMapping("/demo-login")
    public LoginResponse login(@RequestBody Map<String, Object> body) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String role = String.valueOf(body.get("role"));
        String email = switch (role) {
            case "client" -> clientEmail;
            case "trainer" -> trainerEmail;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose client or trainer");
        };
        if (email.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo account is not configured");
        List<Map<String, Object>> accounts = store.rows("SELECT id,status FROM accounts WHERE email=?", email.toLowerCase(Locale.ROOT));
        if (accounts.size() != 1 || !"ACTIVE".equals(accounts.get(0).get("status"))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Seed the demo account first");
        }
        Instant issued = store.now();
        Instant expires = issued.plus(1, ChronoUnit.HOURS);
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("aura-fitness")
                .subject(accounts.get(0).get("id").toString()).issuedAt(issued).expiresAt(expires)
                .claim("principalType", "account").build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expires);
    }
}
