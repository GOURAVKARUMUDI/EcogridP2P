package com.ecogrid.prosumer.security;

import com.ecogrid.prosumer.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.Optional;
import java.util.UUID;

/**
 * Defense-in-depth JWT filter. The API Gateway already validates JWTs before
 * forwarding a request, but this service validates independently so it is
 * still secure if it were ever called directly (bypassing the Gateway) —
 * a requirement called out explicitly in docs/security.md.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ObjectMapper objectMapper = new ObjectMapper();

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

        String token = authHeader.substring(7);
        Optional<Claims> claimsOpt = jwtService.parseClaims(token);

        if (claimsOpt.isEmpty()) {
            writeUnauthorized(response, request.getRequestURI());
            return;
        }

        Claims claims = claimsOpt.get();
        String email = claims.getSubject();
        String role = claims.get("role", String.class);
        Object rawId = claims.get("prosumerId");
        UUID prosumerId = rawId != null ? UUID.fromString(rawId.toString()) : null;

        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        var authToken = new AuthenticatedPrincipal(email, prosumerId, role, authorities);
        var authentication = new UsernamePasswordAuthenticationToken(authToken, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response, String path) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse body = ErrorResponse.of(HttpStatus.UNAUTHORIZED.value(), "TOKEN_INVALID",
                "JWT is invalid, expired, or has been tampered with.", path);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
