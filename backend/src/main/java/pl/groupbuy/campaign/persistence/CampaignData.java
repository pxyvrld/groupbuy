package pl.groupbuy.campaign.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.locationtech.jts.geom.Point;

/**
 * Data of a campaign set by its organizer, used to create and to edit a campaign. The rules
 * (invariants from diagram 03a) are checked by {@link Campaign}.
 *
 * @param description    optional
 * @param imageId        uploaded photo (D39); optional
 * @param pickupLocation point in WGS 84 (SRID 4326), see {@code GeoPoints}
 * @param priceTiers     ascending by {@code minParticipants}
 */
public record CampaignData(
        String title,
        String description,
        Category category,
        UUID imageId,
        BigDecimal basePrice,
        int minParticipants,
        int maxParticipants,
        Instant deadline,
        String pickupAddress,
        Point pickupLocation,
        Instant pickupTime,
        List<Tier> priceTiers) {

    public CampaignData {
        priceTiers = List.copyOf(priceTiers);
    }

    /** Price tier: from {@code minParticipants} participants every participant pays {@code unitPrice}. */
    public record Tier(int minParticipants, BigDecimal unitPrice) {
    }
}
