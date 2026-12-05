package com.aurafitness.config;

import com.aurafitness.exception.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private final ObjectMapper json;
    private final ConcurrentHashMap<String,Window> windows=new ConcurrentHashMap<>();
    public AuthRateLimitFilter(ObjectMapper json) { this.json=json; }
    private static class Window { final long minute; final AtomicInteger count=new AtomicInteger(); Window(long minute) { this.minute=minute; } }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String path=request.getRequestURI();
        if(!"POST".equals(request.getMethod()) || !(path.equals("/api/v1/auth/login")||path.equals("/api/v1/auth/account-login")||path.equals("/api/v1/auth/demo-login")||path.equals("/api/v1/auth/signup")||path.equals("/api/v1/auth/verify-email"))) {
            chain.doFilter(request,response); return;
        }
        long minute=Instant.now().getEpochSecond()/60;
        String key=request.getRemoteAddr()+":"+path;
        Window window=windows.compute(key,(k,prior)->prior==null||prior.minute!=minute?new Window(minute):prior);
        if(window.count.incrementAndGet()>30) {
            response.setStatus(429); response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            json.writeValue(response.getOutputStream(),new ApiError(Instant.now(),429,"RATE_LIMITED","Too many authentication requests",path,Map.of()));
            return;
        }
        chain.doFilter(request,response);
    }
}
