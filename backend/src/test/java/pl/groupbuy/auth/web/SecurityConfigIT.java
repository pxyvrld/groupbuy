package pl.groupbuy.auth.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import pl.groupbuy.IntegrationTest;

@AutoConfigureMockMvc
class SecurityConfigIT extends IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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

    @Test
    void otherRequestsWithoutAuthenticationGetUnauthorized() throws Exception {
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }
}
