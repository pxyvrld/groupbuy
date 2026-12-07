package pl.groupbuy.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.HandlerExceptionResolver;

import pl.groupbuy.auth.service.InvalidTokenException;
import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/**
 * Answers 401 with Problem Details: {@code INVALID_TOKEN} for a bad or expired Bearer token,
 * {@code UNAUTHORIZED} when a protected endpoint is called without a token. The body is written by
 * the MVC exception handling ({@code GlobalExceptionHandler}), so it has the same format as every
 * other error.
 */
class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String UNAUTHORIZED_DETAIL = "Wymagane jest zalogowanie.";
    static final String INVALID_TOKEN_DETAIL = "Token jest nieprawidłowy lub wygasł. Zaloguj się ponownie.";

    private final HandlerExceptionResolver exceptionResolver;

    ProblemDetailsAuthenticationEntryPoint(HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) {
        ApiException problem;
        if (authException instanceof InvalidTokenException) {
            problem = new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_TOKEN, INVALID_TOKEN_DETAIL);
            problem.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
        } else {
            problem = new ApiException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED, UNAUTHORIZED_DETAIL);
            problem.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        exceptionResolver.resolveException(request, response, null, problem);
    }
}
