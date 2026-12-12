package pl.groupbuy.image.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Image that cannot be decoded, or whose resolution exceeds the limit (400 {@code IMAGE_UNREADABLE}). */
public class ImageUnreadableException extends ApiException {

    public ImageUnreadableException(String detail) {
        super(HttpStatus.BAD_REQUEST, ErrorCode.IMAGE_UNREADABLE, detail);
    }

    static ImageUnreadableException damaged() {
        return new ImageUnreadableException("Nie udało się odczytać zdjęcia. Plik może być uszkodzony.");
    }

    static ImageUnreadableException tooManyPixels() {
        return new ImageUnreadableException("Zdjęcie ma zbyt dużą rozdzielczość.");
    }
}
