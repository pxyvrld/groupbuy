package pl.groupbuy.auth.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AppUserDetailsService;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.auth.service.JwtProperties;
import pl.groupbuy.auth.service.JwtService;

@AutoConfigureMockMvc
class SecurityConfigIT extends IntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;
    private static final String GARBAGE_TOKEN = "not.a.jwt";
    private static final String NEARBY = "/api/campaigns/nearby";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtProperties jwtProperties;

    // --- API documentation ---

    @Test
    void openApiSpecificationIsPublic() throws Exception {
        mockMvc.perform(get("/api/docs")).andExpect(status().isOk());
    }

    @Test
    void swaggerUiIsPublicWithItsResources() throws Exception {
        mockMvc.perform(get("/api/docs/ui"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/api/docs/swagger-ui/index.html"));
        mockMvc.perform(get("/api/docs/swagger-ui/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/api/docs/swagger-ui/swagger-initializer.js")).andExpect(status().isOk());
        mockMvc.perform(get("/api/docs/swagger-config")).andExpect(status().isOk());
    }

    // --- health check of the container (D42) ---

    @Test
    void healthIsPublicWithoutDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void otherActuatorEndpointsAreNotExposed() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator")).andExpect(status().isUnauthorized());
    }

    // --- protected endpoints ---

    @Test
    void meWithValidTokenReturnsCurrentUser() throws Exception {
        User user = newUser();

        mockMvc.perform(withToken(get("/api/me"), jwtService.generateToken(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId().toString()))
                .andExpect(jsonPath("$.email").value(user.getEmail()))
                .andExpect(jsonPath("$.displayName").value(user.getDisplayName()))
                .andExpect(jsonPath("$.createdAt").isString());
    }

    @Test
    void protectedEndpointWithoutTokenGivesUnauthorizedProblem() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.UNAUTHORIZED_DETAIL))
                .andExpect(jsonPath("$.instance").value("/api/me"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void campaignParticipantsAreNotPublic() throws Exception {
        mockMvc.perform(get("/api/campaigns/{id}/participants", UUID.randomUUID()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void expiredTokenGivesInvalidToken() throws Exception {
        User user = newUser();
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(2, ChronoUnit.HOURS), ZoneOffset.UTC);
        String expired = new JwtService(jwtProperties, twoHoursAgo).generateToken(user.getId());

        expectInvalidToken(mockMvc.perform(withToken(get("/api/me"), expired)), "/api/me");
    }

    @Test
    void tokenSignedWithAnotherKeyGivesInvalidToken() throws Exception {
        User user = newUser();
        String foreign = new JwtService(new JwtProperties(randomSecret()), Clock.systemUTC())
                .generateToken(user.getId());

        expectInvalidToken(mockMvc.perform(withToken(get("/api/me"), foreign)), "/api/me");
    }

    @Test
    void tokenOfDeletedUserGivesInvalidToken() throws Exception {
        String token = jwtService.generateToken(UUID.randomUUID());

        expectInvalidToken(mockMvc.perform(withToken(get("/api/me"), token)), "/api/me");
    }

    @Test
    void authenticatedButDeniedGivesForbiddenProblem() throws Exception {
        User user = newUser();

        mockMvc.perform(withToken(get(ForbiddenTestController.PATH), jwtService.generateToken(user.getId())))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAccessDeniedHandler.FORBIDDEN_DETAIL))
                .andExpect(jsonPath("$.instance").value(ForbiddenTestController.PATH))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    // --- public endpoints (D25) ---

    @Test
    void publicCampaignEndpointsWithoutTokenAreNotUnauthorized() throws Exception {
        // An unknown campaign: the request passes security and the controller answers 404.
        mockMvc.perform(get("/api/campaigns/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(nearby())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void publicEndpointWithValidTokenIsNotUnauthorized() throws Exception {
        User user = newUser();

        mockMvc.perform(withToken(get("/api/campaigns/{id}", UUID.randomUUID()), jwtService.generateToken(user.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mockMvc.perform(withToken(nearby(), jwtService.generateToken(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void garbageTokenOnPublicEndpointGivesInvalidToken() throws Exception {
        // A valid search: without the token it would answer 200 (see above).
        expectInvalidToken(mockMvc.perform(withToken(nearby(), GARBAGE_TOKEN)), NEARBY);
    }

    @Test
    void tokenWithAlgNoneOnPublicEndpointGivesInvalidToken() throws Exception {
        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
        long exp = Instant.now().plus(1, ChronoUnit.HOURS).getEpochSecond();
        String unsigned = base64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + base64.encodeToString(("{\"sub\":\"" + newUser().getId() + "\",\"exp\":" + exp + "}")
                        .getBytes(StandardCharsets.UTF_8)) + ".";

        expectInvalidToken(mockMvc.perform(withToken(nearby(), unsigned)), NEARBY);
    }

    @Test
    void nonBearerAuthorizationHeaderIsIgnored() throws Exception {
        mockMvc.perform(get("/api/campaigns/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // --- /api/auth/** ignores the Authorization header (D30) ---

    @Test
    void loginAndRegisterIgnoreExpiredOrGarbageToken() throws Exception {
        String email = AuthControllerIT.uniqueEmail();
        String password = "tajne-haslo-1";
        Clock twoHoursAgo = Clock.fixed(Instant.now().minus(2, ChronoUnit.HOURS), ZoneOffset.UTC);
        String expired = new JwtService(jwtProperties, twoHoursAgo).generateToken(UUID.randomUUID());

        mockMvc.perform(withToken(post("/api/auth/register"), GARBAGE_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(AuthControllerIT.json("email", email, "displayName", "Anna", "password", password)))
                .andExpect(status().isCreated());

        for (String token : new String[] {expired, GARBAGE_TOKEN}) {
            mockMvc.perform(withToken(post("/api/auth/login"), token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(AuthControllerIT.json("email", email, "password", password)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").isString());
        }

        mockMvc.perform(withToken(post("/api/auth/register"), expired)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(AuthControllerIT.json("email", AuthControllerIT.uniqueEmail(),
                                "displayName", "Ewa", "password", password)))
                .andExpect(status().isCreated());
    }

    // --- configuration ---

    @Test
    void usersComeFromDatabaseWithoutGeneratedPassword() {
        assertThat(context.getBean(UserDetailsService.class)).isInstanceOf(AppUserDetailsService.class);
        assertThat(context.getBeansOfType(InMemoryUserDetailsManager.class)).isEmpty();
    }

    private void expectInvalidToken(ResultActions result, String path) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.INVALID_TOKEN_DETAIL))
                .andExpect(jsonPath("$.instance").value(path))
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    private User newUser() {
        return authService.register(AuthControllerIT.uniqueEmail(), "Jan Nowak", "tajne-haslo-1");
    }

    /** Valid radius search around Kraków. */
    private static MockHttpServletRequestBuilder nearby() {
        return get(NEARBY).param("lat", "50.0614").param("lng", "19.9366").param("radiusKm", "5");
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String randomSecret() {
        byte[] key = new byte[JwtProperties.MIN_KEY_BYTES];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
