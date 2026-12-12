package pl.groupbuy.image.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;
import pl.groupbuy.common.web.GlobalExceptionHandler;

/** Uploaded file larger than the limit (413 {@code IMAGE_TOO_LARGE}, D39). */
public class ImageTooLargeException extends ApiException {

    public ImageTooLargeException() {
        super(HttpStatus.CONTENT_TOO_LARGE, ErrorCode.IMAGE_TOO_LARGE,
                GlobalExceptionHandler.IMAGE_TOO_LARGE_DETAIL);
    }
}
