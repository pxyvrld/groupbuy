package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/** Cancellation of a completed or already cancelled campaign (409 {@code CAMPAIGN_NOT_CANCELLABLE}, diagram 05). */
public class CampaignNotCancellableException extends ApiException {

    public CampaignNotCancellableException() {
        super(HttpStatus.CONFLICT, ErrorCode.CAMPAIGN_NOT_CANCELLABLE, "Kampanii nie można anulować, bo jest już zakończona lub anulowana.");
    }
}
