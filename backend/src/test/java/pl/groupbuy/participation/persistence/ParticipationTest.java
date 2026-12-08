package pl.groupbuy.participation.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignData;
import pl.groupbuy.campaign.persistence.CampaignRule;
import pl.groupbuy.campaign.persistence.CampaignRuleException;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.common.persistence.GeoPoints;

class ParticipationTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");

    private final Campaign campaign = new Campaign(
            new User("org@example.com", "hash", "Pasieka", NOW),
            new CampaignData("Miód", null, Category.FOOD, null, new BigDecimal("42.00"), 1, 10,
                    NOW.plus(7, ChronoUnit.DAYS), "ul. Królewska 57, Kraków", GeoPoints.of(50.0614, 19.9366),
                    NOW.plus(9, ChronoUnit.DAYS), List.of(new CampaignData.Tier(5, new BigDecimal("36.00")))),
            NOW);

    private final Participation participation =
            new Participation(campaign, new User("jan@example.com", "hash", "Jan", NOW), NOW);

    private void setCampaignStatus(CampaignStatus status) {
        ReflectionTestUtils.setField(campaign, "status", status);
    }

    @Test
    void newParticipationIsActive() {
        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.ACTIVE);
        assertThat(participation.getJoinedAt()).isEqualTo(NOW);
    }

    @Test
    void cancelAndReactivate() {
        participation.cancel();
        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.CANCELLED);

        Instant later = NOW.plusSeconds(3600);
        participation.reactivate(later);

        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.ACTIVE);
        assertThat(participation.getJoinedAt()).isEqualTo(later);
    }

    @Test
    void reactivateOnlyFromCancelled() {
        assertThatIllegalStateException().isThrownBy(() -> participation.reactivate(NOW));
    }

    @Test
    void cancelOnlyFromActive() {
        participation.cancel();

        assertThatIllegalStateException().isThrownBy(participation::cancel);
    }

    @Test
    void markPickedUpInClosedCampaign() {
        setCampaignStatus(CampaignStatus.CLOSED);

        participation.markPickedUp();

        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.PICKED_UP);
    }

    @ParameterizedTest
    @EnumSource(value = CampaignStatus.class, names = "CLOSED", mode = EnumSource.Mode.EXCLUDE)
    void markPickedUpOutsideClosedCampaignIsRejected(CampaignStatus status) {
        setCampaignStatus(status);

        assertRejectedBy(CampaignRule.CAMPAIGN_NOT_CLOSED);
        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.ACTIVE);
    }

    @Test
    void markPickedUpOfCancelledParticipationIsRejected() {
        participation.cancel();
        setCampaignStatus(CampaignStatus.CLOSED);

        assertRejectedBy(CampaignRule.PARTICIPATION_NOT_ACTIVE);
    }

    @Test
    void markPickedUpTwiceIsRejected() {
        setCampaignStatus(CampaignStatus.CLOSED);
        participation.markPickedUp();

        assertRejectedBy(CampaignRule.PARTICIPATION_NOT_ACTIVE);
        assertThat(participation.getStatus()).isEqualTo(ParticipationStatus.PICKED_UP);
    }

    private void assertRejectedBy(CampaignRule rule) {
        assertThatThrownBy(participation::markPickedUp).isInstanceOfSatisfying(CampaignRuleException.class,
                ex -> assertThat(ex.getRule()).isEqualTo(rule));
    }
}
