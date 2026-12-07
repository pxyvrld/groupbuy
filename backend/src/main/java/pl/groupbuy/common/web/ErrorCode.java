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

    /** Unexpected server error. */
    INTERNAL_ERROR
}
