package pl.groupbuy.image.service;

import pl.groupbuy.common.web.ApiException;

/**
 * A campaign refers to a photo it may not use: unknown, deleted by the cleanup, uploaded by someone
 * else or attached to another campaign. One answer for all cases, so it does not tell whether
 * another user's photo exists (400 {@code VALIDATION_ERROR} of {@code imageId}, D39).
 */
public class ImageNotUsableException extends ApiException {

    public static final String FIELD = "imageId";
    public static final String MESSAGE = "Zdjęcie nie istnieje, wygasło albo nie należy do Ciebie.";

    public ImageNotUsableException() {
        super(FIELD, MESSAGE);
    }
}
