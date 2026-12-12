package pl.groupbuy.common.web;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Turns every error into an RFC 9457 Problem Details response with an extra {@code code}
 * property ({@link ErrorCode}). Validation errors also carry an {@code errors} list of
 * {@link FieldViolation}s.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String CODE = "code";
    static final String ERRORS = "errors";
    static final String VALIDATION_DETAIL = "Żądanie zawiera nieprawidłowe dane.";
    static final String INTERNAL_DETAIL = "Wystąpił nieoczekiwany błąd serwera.";
    static final String INVALID_FORMAT_MESSAGE = "Nieprawidłowy format wartości.";
    static final String VERSION_CONFLICT_DETAIL =
            "Dane zostały w międzyczasie zmienione. Odśwież je i spróbuj ponownie.";

    public static final String IMAGE_TOO_LARGE_DETAIL = "Zdjęcie jest za duże. Maksymalny rozmiar pliku to 5 MB.";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.add(violation(error));
        }
        for (ObjectError error : ex.getBindingResult().getGlobalErrors()) {
            errors.add(new FieldViolation(null, error.getDefaultMessage()));
        }
        return validationProblem(ex, errors, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors parameterErrors) {
                for (FieldError error : parameterErrors.getFieldErrors()) {
                    errors.add(violation(error));
                }
            } else {
                String parameter = result.getMethodParameter().getParameterName();
                result.getResolvableErrors()
                        .forEach(error -> errors.add(new FieldViolation(parameter, error.getDefaultMessage())));
            }
        }
        return validationProblem(ex, errors, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = List.of(new FieldViolation(ex.getParameterName(), "Parametr jest wymagany."));
        return validationProblem(ex, errors, headers, status, request);
    }

    /** A multipart request without the expected part, e.g. an upload without {@code file}. */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(MissingServletRequestPartException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = List.of(new FieldViolation(ex.getRequestPartName(), "Plik jest wymagany."));
        return validationProblem(ex, errors, headers, status, request);
    }

    /**
     * The upload exceeded the multipart limit of the server ({@code spring.servlet.multipart}); the
     * only multipart endpoint is the photo upload, hence {@code IMAGE_TOO_LARGE} (D39).
     */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, IMAGE_TOO_LARGE_DETAIL);
        body.setProperty(CODE, ErrorCode.IMAGE_TOO_LARGE.name());
        return handleExceptionInternal(ex, body, headers, HttpStatus.CONTENT_TOO_LARGE, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<FieldViolation> errors = List.of(new FieldViolation(ex.getPropertyName(), INVALID_FORMAT_MESSAGE));
        return validationProblem(ex, errors, headers, status, request);
    }

    /**
     * A body value of a wrong type or format (e.g. an unknown enum constant or a bad date) is a
     * validation error of that field; a body that is not valid JSON stays {@code MALFORMED_REQUEST}.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String field = invalidField(ex);
        if (field != null) {
            List<FieldViolation> errors = List.of(new FieldViolation(field, INVALID_FORMAT_MESSAGE));
            return validationProblem(ex, errors, headers, status, request);
        }
        return super.handleHttpMessageNotReadable(ex, headers, status, request);
    }

    /**
     * Two concurrent edits passed the explicit version check; the {@code @Version} check of the
     * database update rejected the later one (D05).
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Object> handleOptimisticLocking(OptimisticLockingFailureException ex, WebRequest request) {
        ApiException conflict = new ApiException(HttpStatus.CONFLICT, ErrorCode.VERSION_CONFLICT, VERSION_CONFLICT_DETAIL);
        return handleExceptionInternal(ex, conflict.getBody(), new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    /**
     * Fallback for exceptions not handled by Spring MVC. Security exceptions are rethrown so that
     * Spring Security can answer with 401 or 403.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) throws Exception {
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        log.error("Unhandled exception", ex);
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_DETAIL);
        body.setProperty(CODE, ErrorCode.INTERNAL_ERROR.name());
        return handleExceptionInternal(ex, body, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    /**
     * Adds the {@code code} property to every Problem Details body created by Spring MVC and hides
     * internal details of server errors.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem && !hasCode(problem)) {
            ErrorCode code = codeFor(statusCode);
            problem.setProperty(CODE, code.name());
            if (code == ErrorCode.INTERNAL_ERROR) {
                log.error("Server error while handling request", ex);
                problem.setDetail(INTERNAL_DETAIL);
            }
        }
        return response;
    }

    private ResponseEntity<Object> validationProblem(Exception ex, List<FieldViolation> errors, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, VALIDATION_DETAIL);
        body.setProperty(CODE, ErrorCode.VALIDATION_ERROR.name());
        body.setProperty(ERRORS, errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /**
     * A field that could not be converted when binding request parameters to an object (e.g.
     * {@code lat=abc}) gets the same message as a parameter of a wrong type, not the internal
     * conversion error.
     */
    private static FieldViolation violation(FieldError error) {
        String message = error.contains(TypeMismatchException.class) ? INVALID_FORMAT_MESSAGE : error.getDefaultMessage();
        return new FieldViolation(error.getField(), message);
    }

    /** Path of the body field that has a value of a wrong type, e.g. {@code priceTiers[0].unitPrice}. */
    private static String invalidField(HttpMessageNotReadableException ex) {
        if (!(ex.getCause() instanceof MismatchedInputException mismatch) || mismatch.getPath().isEmpty()) {
            return null;
        }
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference reference : mismatch.getPath()) {
            if (reference.getPropertyName() != null) {
                if (!field.isEmpty()) {
                    field.append('.');
                }
                field.append(reference.getPropertyName());
            } else if (reference.getIndex() >= 0) {
                field.append('[').append(reference.getIndex()).append(']');
            }
        }
        return field.isEmpty() ? null : field.toString();
    }

    private static boolean hasCode(ProblemDetail problem) {
        return problem.getProperties() != null && problem.getProperties().containsKey(CODE);
    }

    private static ErrorCode codeFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> ErrorCode.NOT_FOUND;
            case 405, 406, 415 -> ErrorCode.UNSUPPORTED_REQUEST;
            case 409 -> ErrorCode.CONFLICT;
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.MALFORMED_REQUEST;
        };
    }
}
