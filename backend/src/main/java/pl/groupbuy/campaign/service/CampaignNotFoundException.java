package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Campaign with the given id does not exist (404 {@code NOT_FOUND}). */
public class CampaignNotFoundException extends ApiException {

    public CampaignNotFoundException() {
        super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Kampania nie istnieje.");
    }
}
