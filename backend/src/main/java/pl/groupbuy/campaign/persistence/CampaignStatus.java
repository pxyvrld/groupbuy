package pl.groupbuy.campaign.persistence;

import java.util.EnumSet;
import java.util.Set;

/** Campaign states as in diagram 05; OPEN and THRESHOLD_REACHED form the composite state "Aktywna". */
public enum CampaignStatus {
    OPEN,
    THRESHOLD_REACHED,
    CLOSED,
    COMPLETED,
    CANCELLED;

    /** States of the composite state "Aktywna" (diagram 05). */
    public static final Set<CampaignStatus> ACTIVE = EnumSet.of(OPEN, THRESHOLD_REACHED);
}
