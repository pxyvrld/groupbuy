package pl.groupbuy.auth.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Registration with an e-mail address that already has an account (409 {@code EMAIL_TAKEN}). */
public class EmailTakenException extends ApiException {

    public EmailTakenException() {
        super(HttpStatus.CONFLICT, ErrorCode.EMAIL_TAKEN, "Konto z tym adresem e-mail już istnieje.");
    }
}
