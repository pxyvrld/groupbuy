package pl.groupbuy.image.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.GpsDirectory;
import com.jayway.jsonpath.JsonPath;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.auth.service.JwtService;
import pl.groupbuy.image.service.ImageFixtures;
import pl.groupbuy.image.service.ImageStorage;
import pl.groupbuy.image.service.ImageStorage.Variant;

/** Upload and download of campaign photos (D39, D40) through the whole application. */
@AutoConfigureMockMvc
class ImageControllerIT extends IntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ImageStorage storage;

    @Test
    void uploadStoresBothVersionsWithoutMetadata() throws Exception {
        User user = newUser();
        byte[] photo = ImageFixtures.jpegWithExif(ImageFixtures.quadrants(2400, 1600), 1, true);

        MvcResult result = mockMvc.perform(withToken(upload(new MockMultipartFile("file", "IMG_2041.jpg", "image/jpeg",
                        photo)), user))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.imageId").isString())
                .andReturn();
        String body = result.getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(body, "$.imageId"));
        assertThat((String) JsonPath.read(body, "$.url")).isEqualTo("/api/images/" + id);
        assertThat((String) JsonPath.read(body, "$.thumbnailUrl")).isEqualTo("/api/images/" + id + "/thumb");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).endsWith("/api/images/" + id);
        assertThat(jdbc.queryForObject("SELECT owner_id FROM images WHERE id = ?", UUID.class, id))
                .isEqualTo(user.getId());

        // Public, without a token; the file name of the upload is not used on disk.
        byte[] full = download("/api/images/" + id);
        byte[] thumb = download("/api/images/" + id + "/thumb");
        assertThat(size(full)).containsExactly(1200, 800);
        assertThat(size(thumb)).containsExactly(400, 267);
        for (byte[] stored : new byte[][] {full, thumb}) {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(stored));
            assertThat(metadata.getFirstDirectoryOfType(GpsDirectory.class)).isNull();
            assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain(ImageFixtures.CAMERA_MAKE);
        }
        assertThat(storage.path(id, Variant.FULL).getFileName().toString()).isEqualTo(id + ".jpg");
        assertThat(Files.list(storage.path(id, Variant.FULL).getParent())
                .noneMatch(p -> p.getFileName().toString().contains("IMG_2041"))).isTrue();
    }

    @Test
    void downloadHasLongLivedCacheHeaders() throws Exception {
        UUID id = uploadPng(newUser());

        for (String path : new String[] {"/api/images/" + id, "/api/images/" + id + "/thumb"}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age=31536000")))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("immutable")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        }
    }

    @Test
    void uploadWithoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(upload(png("p.png")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void fileOverFiveMegabytesGivesImageTooLarge() throws Exception {
        byte[] tooLarge = Arrays.copyOf(ImageFixtures.jpeg(ImageFixtures.quadrants(64, 64)), MAX_BYTES + 1);

        expectProblem(mockMvc.perform(withToken(upload(new MockMultipartFile("file", "big.jpg", "image/jpeg", tooLarge)),
                newUser())), 413, "IMAGE_TOO_LARGE");
    }

    @Test
    void textFileNamedJpgGivesTypeNotSupported() throws Exception {
        MockMultipartFile text = new MockMultipartFile("file", "zdjecie.jpg", "image/jpeg",
                "To nie jest zdjęcie, tylko tekst.".getBytes(StandardCharsets.UTF_8));

        expectProblem(mockMvc.perform(withToken(upload(text), newUser())), 415, "IMAGE_TYPE_NOT_SUPPORTED");
    }

    @Test
    void damagedImageGivesUnreadable() throws Exception {
        expectProblem(mockMvc.perform(withToken(upload(damagedJpeg()), newUser())), 400, "IMAGE_UNREADABLE");
    }

    @Test
    void requestWithoutFileGivesValidationError() throws Exception {
        mockMvc.perform(withToken(multipart("/api/images"), newUser()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors[0].field").value("file"));
    }

    @Test
    void jsonInsteadOfMultipartGivesUnsupportedRequest() throws Exception {
        mockMvc.perform(withToken(post("/api/images"), newUser()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_REQUEST"));
    }

    @Test
    void unknownImageGivesNotFound() throws Exception {
        UUID unknown = UUID.randomUUID();
        expectProblem(mockMvc.perform(get("/api/images/{id}", unknown)), 404, "NOT_FOUND");
        expectProblem(mockMvc.perform(get("/api/images/{id}/thumb", unknown)), 404, "NOT_FOUND");
    }

    @Test
    void thirtyFirstUploadWithinAnHourGivesUploadLimit() throws Exception {
        User user = newUser();
        // Each attempt that passes the size and type checks counts, even if decoding then fails.
        for (int i = 0; i < 30; i++) {
            mockMvc.perform(withToken(upload(damagedJpeg()), user)).andExpect(status().isBadRequest());
        }

        expectProblem(mockMvc.perform(withToken(upload(png("p.png")), user)), 429, "IMAGE_UPLOAD_LIMIT")
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
        // Another user is not affected.
        mockMvc.perform(withToken(upload(png("p.png")), newUser())).andExpect(status().isCreated());
    }

    // --- helpers ---

    private User newUser() {
        return authService.register("user-" + UUID.randomUUID() + "@example.com", "Anna", "tajne-haslo-1");
    }

    private <B extends AbstractMockHttpServletRequestBuilder<B>> B withToken(B request, User user) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user.getId()));
    }

    private static MockMultipartHttpServletRequestBuilder upload(MockMultipartFile file) {
        return multipart("/api/images").file(file);
    }

    private static MockMultipartFile png(String name) {
        return new MockMultipartFile("file", name, "image/png", ImageFixtures.png(ImageFixtures.quadrants(120, 80)));
    }

    /** JPEG magic bytes followed by a cut-off file. */
    private static MockMultipartFile damagedJpeg() {
        byte[] jpeg = ImageFixtures.jpeg(ImageFixtures.quadrants(64, 64));
        return new MockMultipartFile("file", "cut.jpg", "image/jpeg", Arrays.copyOf(jpeg, 40));
    }

    private UUID uploadPng(User user) throws Exception {
        String body = mockMvc.perform(withToken(upload(png("p.png")), user))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.imageId"));
    }

    private byte[] download(String path) throws Exception {
        return mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andReturn().getResponse().getContentAsByteArray();
    }

    private static int[] size(byte[] jpeg) throws Exception {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(jpeg));
        return new int[] {image.getWidth(), image.getHeight()};
    }

    private static ResultActions expectProblem(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.instance").isString());
    }
}
