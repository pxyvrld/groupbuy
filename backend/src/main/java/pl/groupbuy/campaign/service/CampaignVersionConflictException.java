package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Edit based on an outdated campaign version (409 {@code VERSION_CONFLICT}, D05). */
public class CampaignVersionConflictException extends ApiException {

    public CampaignVersionConflictException() {
        super(HttpStatus.CONFLICT, ErrorCode.VERSION_CONFLICT, "Kampania została w międzyczasie zmieniona. Odśwież dane i spróbuj ponownie.");
    }
}
