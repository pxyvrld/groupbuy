package pl.groupbuy.auth.service;

import org.springframework.security.core.AuthenticationException;

/** Bearer token is malformed, wrongly signed, expired or refers to a user that no longer exists. */
public class InvalidTokenException extends AuthenticationException {

    public InvalidTokenException(String message) {
        super(message);
    }

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }
}
