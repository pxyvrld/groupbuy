package pl.groupbuy.campaign.persistence;

/**
 * Rules of diagram 05 that reject a participation or campaign operation because of the current
 * state. Each rule has an error code of the same name in docs/api.md.
 */
public enum CampaignRule {

    /** Join or leave when the campaign is not OPEN or THRESHOLD_REACHED (also after cancellation, D32). */
    CAMPAIGN_NOT_ACTIVE,

    /** Join or leave at or after the deadline, before the scheduler has closed the campaign (D18). */
    DEADLINE_PASSED,

    /** Join with an existing active participation (D06). */
    ALREADY_JOINED,

    /** Join when all places are taken (FR11). */
    CAMPAIGN_FULL,

    /** Leave without an active participation. */
    NOT_PARTICIPATING,

    /** Completion or marking pick-up when the campaign is not CLOSED (D17). */
    CAMPAIGN_NOT_CLOSED,

    /** Marking pick-up of a participation that is cancelled or already picked up. */
    PARTICIPATION_NOT_ACTIVE
}
