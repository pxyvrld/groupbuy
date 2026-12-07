package pl.groupbuy.auth.web;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/**
 * Login failed (401 {@code INVALID_CREDENTIALS}). The same answer for an unknown e-mail and for a
 * wrong password, so the API does not reveal which accounts exist.
 */
class InvalidCredentialsException extends ApiException {

    InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, "Nieprawidłowy adres e-mail lub hasło.");
    }
}
