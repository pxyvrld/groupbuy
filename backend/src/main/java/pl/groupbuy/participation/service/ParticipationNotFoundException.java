package pl.groupbuy.participation.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Participation with the given id does not exist in the campaign (404 {@code NOT_FOUND}). */
public class ParticipationNotFoundException extends ApiException {

    public ParticipationNotFoundException() {
        super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Uczestnictwo nie istnieje.");
    }
}
