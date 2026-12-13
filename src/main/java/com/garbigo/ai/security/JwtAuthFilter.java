package com.garbigo.ai.security;

import com.garbigo.ai.exception.SessionRejectedException;
import com.garbigo.ai.util.Json;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Every request must carry a valid token from auth-service. The signature and expiry are checked here, then
 * auth-service is asked who the person is and what role they hold, so a revoked or disabled account stops working
 * at once. Nothing is trusted from the request body or from the model.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtService jwt;
    private final UserDirectory directory;

    public JwtAuthFilter(JwtService jwt, UserDirectory directory) {
        this.jwt = jwt;
        this.directory = directory;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || path.equals("/health") || path.equals("/") || path.equals("/console")
                || path.startsWith("/console/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ") || header.length() < 20) {
            reject(response, 401, "Please sign in to use Garbigo AI.");
            return;
        }
        String token = header.substring(7).trim();
        try {
            Claims claims = jwt.verify(token);
            AuthenticatedUser user = directory.resolve(token, jwt.userId(claims));
            var authentication = new UsernamePasswordAuthenticationToken(
                    user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException e) {
            log.debug("Token refused: {}", e.getClass().getSimpleName());
            reject(response, 401, "Your session has expired. Please sign in again.");
            return;
        } catch (SessionRejectedException e) {
            reject(response, 401, e.getMessage());
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(Json.write(Map.of("error", "unauthorized", "message", message)));
    }
}
