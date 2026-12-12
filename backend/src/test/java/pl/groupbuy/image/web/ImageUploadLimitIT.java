package pl.groupbuy.image.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.jayway.jsonpath.JsonPath;

import pl.groupbuy.TestcontainersConfiguration;
import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.auth.service.JwtService;
import pl.groupbuy.image.service.ImageFixtures;

/**
 * The multipart limits of the real server (D39): MockMvc does not parse multipart bodies, so this
 * test sends the request over HTTP to Tomcat. A file over 5 MB and a request over 6 MB both get
 * 413 {@code IMAGE_TOO_LARGE} in the Problem Details format, not a reset connection.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ImageUploadLimitIT {

    private static final String BOUNDARY = "groupbuy-test-boundary";

    @LocalServerPort
    private int port;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtService jwtService;

    /** 5.5 MB: over the file limit, under the request limit; 7 MB: over both. */
    @ParameterizedTest
    @ValueSource(ints = {5_767_168, 7_340_032})
    void oversizedUploadGivesImageTooLarge(int bytes) throws Exception {
        User user = authService.register("user-" + UUID.randomUUID() + "@example.com", "Anna", "tajne-haslo-1");
        byte[] file = Arrays.copyOf(ImageFixtures.jpeg(ImageFixtures.quadrants(64, 64)), bytes);

        HttpResponse<String> response = HttpClient.newHttpClient().send(HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:" + port + "/api/images"))
                        .header("Authorization", "Bearer " + jwtService.generateToken(user.getId()))
                        .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(multipart(file)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat((String) JsonPath.read(response.body(), "$.code")).isEqualTo("IMAGE_TOO_LARGE");
    }

    private static byte[] multipart(byte[] file) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"big.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        body.writeBytes(file);
        body.writeBytes(("\r\n--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        return body.toByteArray();
    }
}
