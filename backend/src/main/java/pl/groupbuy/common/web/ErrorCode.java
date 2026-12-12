package pl.groupbuy.common.web;

/**
 * Machine-readable error codes returned in the {@code code} property of every Problem Details
 * response (see docs/api.md).
 */
public enum ErrorCode {

    /** Request parameters or body fail validation (missing, wrong type, out of range). */
    VALIDATION_ERROR,

    /** Request body cannot be read (malformed JSON). */
    MALFORMED_REQUEST,

    /** Endpoint requires authentication and the request carries no token. */
    UNAUTHORIZED,

    /** Bearer token is malformed, has a wrong signature or has expired. */
    INVALID_TOKEN,

    /** Login failed: unknown e-mail or wrong password. */
    INVALID_CREDENTIALS,

    /** Authenticated user is not allowed to perform the operation. */
    FORBIDDEN,

    /** Resource does not exist. */
    NOT_FOUND,

    /** HTTP method or media type not supported by the endpoint. */
    UNSUPPORTED_REQUEST,

    /** Operation conflicts with the current state of the resource. */
    CONFLICT,

    /** Registration with an e-mail address that already has an account. */
    EMAIL_TAKEN,

    /** Campaign edit while the campaign has active participations or is no longer open (D16). */
    CAMPAIGN_NOT_EDITABLE,

    /** Campaign edit based on an outdated {@code version} (optimistic locking, D05). */
    VERSION_CONFLICT,

    /** Cancellation of a campaign that is already completed or cancelled. */
    CAMPAIGN_NOT_CANCELLABLE,

    /** Join or leave when the campaign is not OPEN or THRESHOLD_REACHED, also after cancellation (D32). */
    CAMPAIGN_NOT_ACTIVE,

    /** Join or leave at or after the campaign's deadline (D18). */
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
    PARTICIPATION_NOT_ACTIVE,

    /** Uploaded file larger than 5 MB (D39). */
    IMAGE_TOO_LARGE,

    /** Uploaded file is not a JPEG, PNG or WebP image by its content (D39). */
    IMAGE_TYPE_NOT_SUPPORTED,

    /** Uploaded image cannot be decoded: damaged, or its resolution exceeds the limit (D39). */
    IMAGE_UNREADABLE,

    /** Too many uploads by one user within an hour (D39). */
    IMAGE_UPLOAD_LIMIT,

    /** Unexpected server error. */
    INTERNAL_ERROR
}
