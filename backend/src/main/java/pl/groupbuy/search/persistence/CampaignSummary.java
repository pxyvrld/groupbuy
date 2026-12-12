package pl.groupbuy.search.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;

/**
 * One row of the radius search ({@link CampaignSearchRepository}): the campaign columns needed for
 * the summary and the distance from the search point. Pickup coordinates are already split into
 * latitude and longitude.
 */
public interface CampaignSummary {

    UUID getId();

    String getTitle();

    Category getCategory();

    String getImageUrl();

    BigDecimal getBasePrice();

    int getParticipantCount();

    int getMinParticipants();

    int getMaxParticipants();

    Instant getDeadline();

    Instant getPickupTime();

    String getPickupAddress();

    double getPickupLat();

    double getPickupLng();

    CampaignStatus getStatus();

    Instant getCreatedAt();

    /** Distance from the search point in metres, on the WGS 84 ellipsoid. */
    double getDistanceM();
}
