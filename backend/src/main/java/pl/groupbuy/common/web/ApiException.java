package pl.groupbuy.common.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Error with a fixed HTTP status, {@link ErrorCode} and user-facing detail. The Problem Details body
 * already carries the {@code code} property, so {@link GlobalExceptionHandler} keeps it as is.
 */
public class ApiException extends ErrorResponseException {

    private final ErrorCode code;

    public ApiException(HttpStatus status, ErrorCode code, String detail) {
        super(status, problem(status, code, detail), null);
        this.code = code;
    }

    /**
     * {@code VALIDATION_ERROR} of one field found by a service (e.g. a reference that needs the
     * database to check), with the same {@code errors} list as a validation error of the request.
     */
    protected ApiException(String field, String message) {
        this(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, GlobalExceptionHandler.VALIDATION_DETAIL);
        getBody().setProperty(GlobalExceptionHandler.ERRORS, List.of(new FieldViolation(field, message)));
    }

    public ErrorCode getCode() {
        return code;
    }

    private static ProblemDetail problem(HttpStatus status, ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty(GlobalExceptionHandler.CODE, code.name());
        return problem;
    }
}
