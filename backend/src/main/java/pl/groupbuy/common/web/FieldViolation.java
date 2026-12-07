package pl.groupbuy.common.web;

/**
 * One entry of the {@code errors} list in a {@code VALIDATION_ERROR} response.
 *
 * @param field   name of the request field or parameter; {@code null} for an error of the whole object
 * @param message human-readable description of the problem
 */
public record FieldViolation(String field, String message) {
}
