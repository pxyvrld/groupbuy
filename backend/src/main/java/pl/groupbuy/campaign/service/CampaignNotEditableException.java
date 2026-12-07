package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Edit of a campaign with active participations or not in state OPEN (409 {@code CAMPAIGN_NOT_EDITABLE}, D16). */
public class CampaignNotEditableException extends ApiException {

    public CampaignNotEditableException() {
        super(HttpStatus.CONFLICT, ErrorCode.CAMPAIGN_NOT_EDITABLE, "Kampanii nie można już edytować: ma aktywnych uczestników albo nie jest otwarta.");
    }
}
