package pl.groupbuy.image.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** File content is not JPEG, PNG or WebP, whatever its name or declared type (415, D39). */
public class ImageTypeNotSupportedException extends ApiException {

    public ImageTypeNotSupportedException() {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCode.IMAGE_TYPE_NOT_SUPPORTED,
                "Plik nie jest zdjęciem w formacie JPEG, PNG ani WebP.");
    }
}
