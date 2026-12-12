package pl.groupbuy.image.web;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;
import pl.groupbuy.image.persistence.Image;
import pl.groupbuy.image.service.ImageService;
import pl.groupbuy.image.service.ImageStorage;
import pl.groupbuy.image.service.ImageStorage.Variant;

/**
 * Upload of campaign photos by a logged-in user and public download of the stored versions (D39).
 * The content under an id never changes (a new upload gets a new id), so browsers and proxies may
 * keep the files for a year without asking again.
 */
@RestController
@RequestMapping(ImageDto.BASE_PATH)
public class ImageController {

    static final String FILE_PART = "file";

    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

    private final ImageService imageService;
    private final ImageStorage storage;

    public ImageController(ImageService imageService, ImageStorage storage) {
        this.imageService = imageService;
        this.storage = storage;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageDto> upload(@RequestPart(FILE_PART) MultipartFile file,
            @AuthenticationPrincipal UUID userId) {
        Image image = imageService.upload(file, userId);
        ImageDto dto = ImageDto.of(image.getId());
        return ResponseEntity.created(URI.create(dto.url())).body(dto);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> full(@PathVariable UUID id) {
        return serve(storage.path(id, Variant.FULL));
    }

    @GetMapping("/{id}/thumb")
    public ResponseEntity<Resource> thumbnail(@PathVariable UUID id) {
        return serve(storage.path(id, Variant.THUMBNAIL));
    }

    private static ResponseEntity<Resource> serve(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                    "Zdjęcie nie istnieje.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CACHE)
                .body(new FileSystemResource(file));
    }
}
