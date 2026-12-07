package pl.groupbuy.auth.web;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import pl.groupbuy.auth.service.AuthUser;
import pl.groupbuy.auth.service.InvalidTokenException;
import pl.groupbuy.auth.service.JwtService;

/**
 * Optional authentication with a Bearer token (diagram 06e, D25). Without a token the request goes
 * on as anonymous; with a valid token the security context holds the user id and {@code ROLE_USER};
 * an invalid or expired token ends the request with 401, also on public endpoints.
 *
 * <p>Requests matched by {@code skipped} ({@code /api/auth/**}) are not filtered at all and their
 * {@code Authorization} header is ignored, so a client with an old expired token can still log in
 * or register (D30).
 *
 * <p>Created in {@link SecurityConfig}, not as a bean, so it is not registered twice (also as a
 * servlet filter).
 */
class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AuthenticationEntryPoint entryPoint;
    private final RequestMatcher skipped;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    JwtAuthFilter(JwtService jwtService, AuthenticationEntryPoint entryPoint, RequestMatcher skipped) {
        this.jwtService = jwtService;
        this.entryPoint = entryPoint;
        this.skipped = skipped;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return skipped.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            chain.doFilter(request, response);
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).strip();
        UUID userId;
        try {
            userId = jwtService.validate(token);
        } catch (InvalidTokenException ex) {
            contextHolder.clearContext();
            entryPoint.commence(request, response, ex);
            return;
        }
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, AuthUser.AUTHORITIES));
        contextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
