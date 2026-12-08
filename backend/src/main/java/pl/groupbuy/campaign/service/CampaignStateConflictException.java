package pl.groupbuy.campaign.service;

import org.springframework.http.HttpStatus;

import pl.groupbuy.campaign.persistence.CampaignRule;
import pl.groupbuy.campaign.persistence.CampaignRuleException;
import pl.groupbuy.common.web.ApiException;
import pl.groupbuy.common.web.ErrorCode;

/**
 * A participation or campaign operation rejected by the state of the campaign or participation
 * (409, diagram 05). Each {@link CampaignRule} has its own {@link ErrorCode} (docs/api.md).
 */
public class CampaignStateConflictException extends ApiException {

    public CampaignStateConflictException(CampaignRuleException ex) {
        this(ex.getRule());
    }

    public CampaignStateConflictException(CampaignRule rule) {
        super(HttpStatus.CONFLICT, code(rule), detail(rule));
    }

    private static ErrorCode code(CampaignRule rule) {
        return switch (rule) {
            case CAMPAIGN_NOT_ACTIVE -> ErrorCode.CAMPAIGN_NOT_ACTIVE;
            case DEADLINE_PASSED -> ErrorCode.DEADLINE_PASSED;
            case ALREADY_JOINED -> ErrorCode.ALREADY_JOINED;
            case CAMPAIGN_FULL -> ErrorCode.CAMPAIGN_FULL;
            case NOT_PARTICIPATING -> ErrorCode.NOT_PARTICIPATING;
            case CAMPAIGN_NOT_CLOSED -> ErrorCode.CAMPAIGN_NOT_CLOSED;
            case PARTICIPATION_NOT_ACTIVE -> ErrorCode.PARTICIPATION_NOT_ACTIVE;
        };
    }

    private static String detail(CampaignRule rule) {
        return switch (rule) {
            case CAMPAIGN_NOT_ACTIVE -> "Kampania nie przyjmuje już zgłoszeń ani rezygnacji.";
            case DEADLINE_PASSED -> "Termin zbiórki minął.";
            case ALREADY_JOINED -> "Już uczestniczysz w tej kampanii.";
            case CAMPAIGN_FULL -> "Brak wolnych miejsc.";
            case NOT_PARTICIPATING -> "Nie uczestniczysz w tej kampanii.";
            case CAMPAIGN_NOT_CLOSED -> "Operacja jest możliwa tylko dla kampanii zamkniętej, oczekującej na odbiór.";
            case PARTICIPATION_NOT_ACTIVE -> "Uczestnictwo nie jest aktywne: zostało anulowane albo odbiór już oznaczono.";
        };
    }
}
