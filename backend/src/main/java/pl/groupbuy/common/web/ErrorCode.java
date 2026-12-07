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

    /** Resource does not exist. */
    NOT_FOUND,

    /** HTTP method or media type not supported by the endpoint. */
    UNSUPPORTED_REQUEST,

    /** Operation conflicts with the current state of the resource. */
    CONFLICT,

    /** Unexpected server error. */
    INTERNAL_ERROR
}
