package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Operation reserved for the campaign's organizer called by another user (403 {@code FORBIDDEN}, D03). */
public class NotCampaignOrganizerException extends ApiException {

    public NotCampaignOrganizerException() {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Tylko organizator może wykonać tę operację na kampanii.");
    }
}
