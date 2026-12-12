package pl.groupbuy.image.web;

import java.util.UUID;

/**
 * A stored photo (docs/api.md): its id, for a campaign to refer to, and the paths of both versions,
 * relative to the site, served by {@link ImageController}.
 *
 * @param url          the full version, longer side at most 1200 px
 * @param thumbnailUrl the thumbnail, longer side at most 400 px
 */
public record ImageDto(UUID imageId, String url, String thumbnailUrl) {

    static final String BASE_PATH = "/api/images";

    /** The photo with the given id; {@code null} when there is none (a campaign without a photo). */
    public static ImageDto of(UUID imageId) {
        if (imageId == null) {
            return null;
        }
        String url = BASE_PATH + "/" + imageId;
        return new ImageDto(imageId, url, url + "/thumb");
    }
}
