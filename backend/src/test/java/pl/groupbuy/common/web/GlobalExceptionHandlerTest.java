package pl.groupbuy.common.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

// Security filters are off; without the in-memory user Spring Security logs no generated password.
@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void uploadOverMultipartLimitGivesImageTooLarge() throws Exception {
        mockMvc.perform(post("/test/upload"))
                .andExpect(status().isContentTooLarge())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("IMAGE_TOO_LARGE"))
                .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.IMAGE_TOO_LARGE_DETAIL));
    }

    @Test
    void fieldErrorOfServiceLooksLikeValidationError() throws Exception {
        mockMvc.perform(get("/test/field-error"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.VALIDATION_DETAIL))
                .andExpect(jsonPath("$.errors[0].field").value("imageId"))
                .andExpect(jsonPath("$.errors[0].message").value("Zdjęcie nie istnieje."));
    }

    @Test
    void invalidRequestBodyGivesValidationErrorWithFieldList() throws Exception {
        mockMvc.perform(post("/test/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"count\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.VALIDATION_DETAIL))
                .andExpect(jsonPath("$.instance").value("/test/body"))
                .andExpect(jsonPath("$.errors[*].field").value(containsInAnyOrder("name", "count")));
    }

    @Test
    void parameterOutOfRangeGivesValidationErrorForThatParameter() throws Exception {
        mockMvc.perform(get("/test/radius").param("radiusKm", "80"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("radiusKm"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
    }

    @Test
    void missingParameterGivesValidationError() throws Exception {
        mockMvc.perform(get("/test/radius"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("radiusKm"));
    }

    @Test
    void parameterOfWrongTypeGivesValidationError() throws Exception {
        mockMvc.perform(get("/test/radius").param("radiusKm", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("radiusKm"));
    }

    @Test
    void malformedJsonGivesMalformedRequest() throws Exception {
        mockMvc.perform(post("/test/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void bodyValueOfWrongTypeGivesValidationErrorForThatField() throws Exception {
        mockMvc.perform(post("/test/typed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\": \"XYZ\", \"items\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("kind"))
                .andExpect(jsonPath("$.errors[0].message").value(GlobalExceptionHandler.INVALID_FORMAT_MESSAGE));
    }

    @Test
    void nestedBodyValueOfWrongTypeGivesPathOfTheField() throws Exception {
        mockMvc.perform(post("/test/typed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\": \"A\", \"items\": [{\"price\": 1, \"at\": \"2026-12-20T18:00:00Z\"},"
                                + " {\"price\": \"dużo\", \"at\": \"2026-12-20T18:00:00Z\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("items[1].price"));
    }

    @Test
    void badDateInBodyGivesValidationErrorForThatField() throws Exception {
        mockMvc.perform(post("/test/typed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"kind\": \"A\", \"items\": [{\"price\": 1, \"at\": \"jutro\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("items[0].at"));
    }

    @Test
    void bodyOfWrongShapeGivesMalformedRequest() throws Exception {
        mockMvc.perform(post("/test/typed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[1, 2]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void optimisticLockingFailureGivesVersionConflict() throws Exception {
        mockMvc.perform(get("/test/stale"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"))
                .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.VERSION_CONFLICT_DETAIL))
                .andExpect(jsonPath("$.instance").value("/test/stale"));
    }

    @Test
    void unknownPathGivesNotFound() throws Exception {
        mockMvc.perform(get("/test/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unsupportedMethodGivesUnsupportedRequest() throws Exception {
        mockMvc.perform(put("/test/radius"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_REQUEST"));
    }

    @Test
    void errorResponseExceptionKeepsStatusAndGetsCode() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void apiExceptionKeepsItsOwnCode() throws Exception {
        mockMvc.perform(get("/test/api-exception"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
                .andExpect(jsonPath("$.detail").value("Adres zajęty."))
                .andExpect(jsonPath("$.instance").value("/test/api-exception"));
    }

    @Test
    void unexpectedExceptionGivesInternalErrorWithoutInternalDetails() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.INTERNAL_DETAIL))
                .andExpect(content().string(not(containsString("secret internal state"))));
    }

    @Test
    void accessDeniedIsLeftToSpringSecurity() {
        assertThatThrownBy(() -> mockMvc.perform(get("/test/denied")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }

    record TestBody(@NotBlank String name, @Min(1) int count) {
    }

    enum Kind { A, B }

    record TypedItem(BigDecimal price, Instant at) {
    }

    record TypedBody(Kind kind, List<TypedItem> items) {
    }

    @RestController
    @RequestMapping("/test")
    static class TestController {

        @PostMapping("/body")
        String body(@Valid @RequestBody TestBody body) {
            return "ok";
        }

        @PostMapping("/typed")
        String typed(@RequestBody TypedBody body) {
            return "ok";
        }

        @GetMapping("/stale")
        String stale() {
            throw new ObjectOptimisticLockingFailureException(Object.class, "id");
        }

        @GetMapping("/radius")
        String radius(@RequestParam @DecimalMin("0.5") @DecimalMax("50") double radiusKm) {
            return "ok";
        }

        @GetMapping("/conflict")
        String conflict() {
            throw new ErrorResponseException(HttpStatus.CONFLICT);
        }

        @GetMapping("/api-exception")
        String apiException() {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.EMAIL_TAKEN, "Adres zajęty.");
        }

        @PostMapping("/upload")
        String upload() {
            throw new MaxUploadSizeExceededException(5 * 1024 * 1024);
        }

        /** A service-side check of one field, as {@code ImageNotUsableException}. */
        @GetMapping("/field-error")
        String fieldError() {
            throw new ApiException("imageId", "Zdjęcie nie istnieje.") {
            };
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret internal state");
        }

        @GetMapping("/denied")
        String denied() {
            throw new AccessDeniedException("denied");
        }
    }
}
