package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Defense-in-depth JWT filter. The API Gateway already validates JWTs before
 * forwarding a request, but this service validates independently so it is
 * still secure if it were ever called directly (bypassing the Gateway).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7).trim();
        JwtService.ParseResult parseResult = jwtService.parseAndValidate(token);

        if (!parseResult.valid()) {
            String message = "TOKEN_EXPIRED".equals(parseResult.errorCode())
                    ? "JWT has expired. Please log in again."
                    : "JWT is invalid, expired, or has been tampered with.";
            writeUnauthorized(response, request.getRequestURI(), parseResult.errorCode(), message);
            return;
        }

        Claims claims = parseResult.claims();
        String email = claims.getSubject();
        String role = claims.get("role", String.class);
        Object rawId = claims.get("prosumerId");
        UUID prosumerId;
        try {
            prosumerId = rawId != null ? UUID.fromString(rawId.toString()) : null;
        } catch (IllegalArgumentException ex) {
            writeUnauthorized(response, request.getRequestURI(), "TOKEN_INVALID", "JWT contains malformed prosumerId claim.");
            return;
        }
        if (!StringUtils.hasText(role) || prosumerId == null) {
            writeUnauthorized(response, request.getRequestURI(), "TOKEN_INVALID", "JWT is missing required role/prosumerId claims.");
            return;
        }

        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var authToken = new AuthenticatedPrincipal(email, prosumerId, role, authorities);
        var authentication = new UsernamePasswordAuthenticationToken(authToken, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String path, String errorCode, String message) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse body = ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), errorCode, message, path);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
