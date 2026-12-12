package pl.groupbuy.auth.web;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.servlet.HandlerExceptionResolver;

import pl.groupbuy.auth.service.JwtProperties;
import pl.groupbuy.auth.service.JwtService;

/**
 * Stateless security with JWT (D09, D25, D30): no session, no CSRF (the token travels in a header,
 * not in a cookie). Public: authentication endpoints, campaign search and details, stored photos
 * (D39), API documentation, the health check (D42); everything else requires a valid Bearer token. 401 and 403 are Problem Details
 * with a {@code code}.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    /** OpenAPI JSON, Swagger UI redirect and its static resources (served under /api/docs/swagger-ui/). */
    static final String[] PUBLIC_DOCS = {"/api/docs", "/api/docs/**"};

    /** Registration and login; the JWT filter skips them (D30). */
    static final String AUTH_ENDPOINTS = "/api/auth/**";

    /** Campaign search and details: public, optionally with a token (D09, D25, diagram 06e). */
    static final String[] PUBLIC_CAMPAIGN_READS = {"/api/campaigns/nearby", "/api/campaigns/{id}"};

    /** Stored photos, both versions: public like the campaigns that show them (D39); upload needs a token. */
    static final String[] PUBLIC_IMAGE_READS = {"/api/images/{id}", "/api/images/{id}/thumb"};

    /** Health check of the container with its probes (D42); outside /api, so nginx does not forward it. */
    static final String HEALTH = "/actuator/health/**";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        var entryPoint = new ProblemDetailsAuthenticationEntryPoint(exceptionResolver);
        var jwtFilter = new JwtAuthFilter(jwtService, entryPoint,
                PathPatternRequestMatcher.withDefaults().matcher(AUTH_ENDPOINTS));
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler(exceptionResolver)))
                .addFilterBefore(jwtFilter, AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(AUTH_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_CAMPAIGN_READS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_IMAGE_READS).permitAll()
                        .requestMatchers(PUBLIC_DOCS).permitAll()
                        .requestMatchers(HttpMethod.GET, HEALTH).permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Login (06c): e-mail and password checked against the BCrypt hash from the database. */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        var provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
