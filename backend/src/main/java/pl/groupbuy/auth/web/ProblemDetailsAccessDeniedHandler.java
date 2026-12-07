package pl.groupbuy.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/**
 * Answers 403 {@code FORBIDDEN} with Problem Details when an authenticated user is denied access.
 * The body is written by the MVC exception handling, like every other error.
 */
class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    static final String FORBIDDEN_DETAIL = "Brak uprawnień do wykonania tej operacji.";

    private final HandlerExceptionResolver exceptionResolver;

    ProblemDetailsAccessDeniedHandler(HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) {
        exceptionResolver.resolveException(request, response, null,
                new ApiException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, FORBIDDEN_DETAIL));
    }
}
