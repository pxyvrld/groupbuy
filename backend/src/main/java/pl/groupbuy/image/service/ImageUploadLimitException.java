package pl.groupbuy.image.service;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Too many uploads within an hour (429 {@code IMAGE_UPLOAD_LIMIT} with {@code Retry-After}, D39). */
public class ImageUploadLimitException extends ApiException {

    private final long retryAfterSeconds;

    public ImageUploadLimitException(Duration retryAfter) {
        super(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.IMAGE_UPLOAD_LIMIT,
                "Wysłano zbyt wiele zdjęć. Spróbuj ponownie później.");
        // Whole seconds, at least 1: Retry-After 0 would invite an immediate retry.
        this.retryAfterSeconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);
        getHeaders().set(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
