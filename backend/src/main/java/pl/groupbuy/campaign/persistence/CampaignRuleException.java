package pl.groupbuy.campaign.persistence;

/**
 * An operation on a campaign or participation broke a {@link CampaignRule}. Thrown by the entities
 * (D07), so the rules are testable without Spring; services translate it into a 409 response.
 */
public class CampaignRuleException extends RuntimeException {

    private final CampaignRule rule;

    public CampaignRuleException(CampaignRule rule) {
        super(rule.name());
        this.rule = rule;
    }

    public CampaignRule getRule() {
        return rule;
    }
}
