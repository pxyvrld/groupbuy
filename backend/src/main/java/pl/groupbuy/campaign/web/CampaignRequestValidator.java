package pl.groupbuy.campaign.web;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Checks {@link ValidCampaignRequest}. Created by Spring, so the current time comes from the
 * injected {@link Clock} (D11). Missing values are skipped: the field annotations report them.
 */
class CampaignRequestValidator implements ConstraintValidator<ValidCampaignRequest, CampaignRequest> {

    static final String MAX_BELOW_MIN = "nie może być mniejsze niż minimalna liczba uczestników";
    static final String DEADLINE_NOT_IN_FUTURE = "musi być w przyszłości";
    static final String PICKUP_NOT_AFTER_DEADLINE = "musi być późniejszy niż termin zbiórki";
    static final String TIERS_NOT_ASCENDING = "progi muszą rosnąć według liczby uczestników";
    static final String TIER_ABOVE_MAX = "nie może przekraczać limitu miejsc";
    static final String TIER_PRICE_NOT_BELOW_BASE = "musi być niższa od ceny bazowej";
    static final String TIER_PRICES_NOT_DESCENDING = "musi być niższa niż w poprzednim progu";

    private final Clock clock;

    public CampaignRequestValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isValid(CampaignRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        boolean valid = true;
        if (request.minParticipants() != null && request.maxParticipants() != null
                && request.maxParticipants() < request.minParticipants()) {
            valid = violation(context, MAX_BELOW_MIN, "maxParticipants");
        }
        if (request.deadline() != null && !request.deadline().isAfter(clock.instant())) {
            valid = violation(context, DEADLINE_NOT_IN_FUTURE, "deadline");
        }
        if (request.deadline() != null && request.pickupTime() != null
                && !request.pickupTime().isAfter(request.deadline())) {
            valid = violation(context, PICKUP_NOT_AFTER_DEADLINE, "pickupTime");
        }
        return validTiers(request, context) && valid;
    }

    private static boolean validTiers(CampaignRequest request, ConstraintValidatorContext context) {
        List<CampaignRequest.PriceTierRequest> tiers = request.priceTiers();
        if (tiers == null) {
            return true;
        }
        boolean valid = true;
        CampaignRequest.PriceTierRequest previous = null;
        for (int i = 0; i < tiers.size(); i++) {
            CampaignRequest.PriceTierRequest tier = tiers.get(i);
            if (tier == null) {
                previous = null;
                continue;
            }
            Integer min = tier.minParticipants();
            if (min != null) {
                if (previous != null && previous.minParticipants() != null && min <= previous.minParticipants()) {
                    valid = tierViolation(context, TIERS_NOT_ASCENDING, i, "minParticipants");
                } else if (request.maxParticipants() != null && min > request.maxParticipants()) {
                    valid = tierViolation(context, TIER_ABOVE_MAX, i, "minParticipants");
                }
            }
            BigDecimal price = tier.unitPrice();
            if (price != null) {
                if (previous != null && previous.unitPrice() != null && price.compareTo(previous.unitPrice()) >= 0) {
                    valid = tierViolation(context, TIER_PRICES_NOT_DESCENDING, i, "unitPrice");
                } else if (request.basePrice() != null && price.compareTo(request.basePrice()) >= 0) {
                    valid = tierViolation(context, TIER_PRICE_NOT_BELOW_BASE, i, "unitPrice");
                }
            }
            previous = tier;
        }
        return valid;
    }

    private static boolean violation(ConstraintValidatorContext context, String message, String field) {
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        return false;
    }

    private static boolean tierViolation(ConstraintValidatorContext context, String message, int index, String field) {
        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode("priceTiers")
                .addPropertyNode(field).inIterable().atIndex(index)
                .addConstraintViolation();
        return false;
    }
}
