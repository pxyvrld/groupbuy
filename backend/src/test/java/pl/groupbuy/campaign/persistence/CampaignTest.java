package pl.groupbuy.campaign.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.campaign.persistence.CampaignData.Tier;
import pl.groupbuy.common.persistence.GeoPoints;

class CampaignTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");
    private static final Instant DEADLINE = NOW.plus(7, ChronoUnit.DAYS);
    private static final Instant PICKUP_TIME = DEADLINE.plus(2, ChronoUnit.DAYS);

    private static final User ORGANIZER = new User("org@example.com", "hash", "Pasieka", NOW);

    /** Base price 42; from 5 participants 36, from 10 participants 32; limit 20. */
    private static CampaignData data(List<Tier> tiers) {
        return data(new BigDecimal("42.00"), 3, 20, DEADLINE, PICKUP_TIME, tiers);
    }

    private static CampaignData data(BigDecimal basePrice, int min, int max, Instant deadline, Instant pickupTime,
            List<Tier> tiers) {
        return new CampaignData("Miód wielokwiatowy", "Opis", Category.FOOD, null, basePrice, min, max, deadline,
                "ul. Królewska 57, Kraków", GeoPoints.of(50.0614, 19.9366), pickupTime, tiers);
    }

    private static List<Tier> defaultTiers() {
        return List.of(tier(5, "36.00"), tier(10, "32.00"));
    }

    private static Tier tier(int minParticipants, String unitPrice) {
        return new Tier(minParticipants, new BigDecimal(unitPrice));
    }

    private static Campaign campaign() {
        return new Campaign(ORGANIZER, data(defaultTiers()), NOW);
    }

    private static void setParticipantCount(Campaign campaign, int count) {
        ReflectionTestUtils.setField(campaign, "participantCount", count);
    }

    private static void setStatus(Campaign campaign, CampaignStatus status) {
        ReflectionTestUtils.setField(campaign, "status", status);
    }

    // --- new campaign ---

    @Test
    void newCampaignIsOpenWithoutParticipantsAtBasePrice() {
        Campaign campaign = campaign();

        assertThat(campaign.getStatus()).isEqualTo(CampaignStatus.OPEN);
        assertThat(campaign.getParticipantCount()).isZero();
        assertThat(campaign.currentUnitPrice()).isEqualByComparingTo("42.00");
        assertThat(campaign.getCreatedAt()).isEqualTo(NOW);
        assertThat(campaign.getPriceTiers()).extracting(PriceTier::getMinParticipants).containsExactly(5, 10);
    }

    // --- price tiers ---

    @ParameterizedTest(name = "{0} participants -> {1}")
    @CsvSource({
            "0, 42.00",
            "4, 42.00",
            "5, 36.00",
            "9, 36.00",
            "10, 32.00",
            "20, 32.00"})
    void unitPriceFollowsTierBoundaries(int participants, String expectedPrice) {
        assertThat(campaign().unitPriceFor(participants)).isEqualByComparingTo(expectedPrice);
    }

    @ParameterizedTest(name = "{0} participants -> {1}")
    @CsvSource({
            "4, 42.00",
            "5, 36.00",
            "9, 36.00",
            "10, 32.00",
            "20, 32.00"})
    void sharedPriceRuleDoesNotDependOnTierOrder(int participants, String expectedPrice) {
        Campaign campaign = campaign();
        List<PriceTier> descending = campaign.getPriceTiers().reversed();

        assertThat(Campaign.unitPriceFor(new BigDecimal("42.00"), descending, participants))
                .isEqualByComparingTo(expectedPrice)
                .isEqualByComparingTo(campaign.unitPriceFor(participants));
    }

    @Test
    void sharedPriceRuleWithoutTiersGivesBasePrice() {
        assertThat(Campaign.unitPriceFor(new BigDecimal("42.00"), List.of(), 100)).isEqualByComparingTo("42.00");
    }

    @ParameterizedTest(name = "{0} participants -> {1}")
    @CsvSource({
            "4, 42.00",
            "5, 36.00",
            "10, 32.00"})
    void currentUnitPriceUsesParticipantCount(int participants, String expectedPrice) {
        Campaign campaign = campaign();
        setParticipantCount(campaign, participants);

        assertThat(campaign.currentUnitPrice()).isEqualByComparingTo(expectedPrice);
    }

    @ParameterizedTest(name = "{0} participants -> next tier from {1}")
    @CsvSource({
            "0, 5",
            "4, 5",
            "5, 10",
            "9, 10"})
    void nextTierIsFirstTierNotReached(int participants, int expectedMin) {
        Campaign campaign = campaign();
        setParticipantCount(campaign, participants);

        assertThat(campaign.nextTier()).get().extracting(PriceTier::getMinParticipants).isEqualTo(expectedMin);
    }

    @Test
    void noNextTierAfterLastTierIsReached() {
        Campaign campaign = campaign();
        setParticipantCount(campaign, 10);

        assertThat(campaign.nextTier()).isEmpty();
    }

    // --- editing (D16) ---

    @Test
    void openCampaignWithoutParticipantsIsEditable() {
        assertThat(campaign().isEditable()).isTrue();
    }

    @Test
    void campaignWithParticipantsIsNotEditable() {
        Campaign campaign = campaign();
        setParticipantCount(campaign, 1);

        assertThat(campaign.isEditable()).isFalse();
        assertThatIllegalStateException().isThrownBy(() -> campaign.update(data(defaultTiers())));
    }

    @Test
    void cancelledCampaignIsNotEditable() {
        Campaign campaign = campaign();
        campaign.cancel();

        assertThat(campaign.isEditable()).isFalse();
    }

    @Test
    void updateReplacesDataAndMergesTiersByThreshold() {
        Campaign campaign = campaign();
        PriceTier tierFrom5 = campaign.getPriceTiers().get(0);

        campaign.update(data(new BigDecimal("40.00"), 2, 30, DEADLINE, PICKUP_TIME,
                List.of(tier(5, "35.00"), tier(15, "30.00"))));

        assertThat(campaign.getBasePrice()).isEqualByComparingTo("40.00");
        assertThat(campaign.getMaxParticipants()).isEqualTo(30);
        assertThat(campaign.getPriceTiers())
                .extracting(PriceTier::getMinParticipants, tier -> tier.getUnitPrice().toPlainString())
                .containsExactly(
                        tuple(5, "35.00"),
                        tuple(15, "30.00"));
        assertThat(campaign.getPriceTiers().get(0)).isSameAs(tierFrom5);
    }

    @Test
    void updateChecksInvariants() {
        Campaign campaign = campaign();

        assertThatIllegalArgumentException().isThrownBy(() -> campaign.update(data(List.of())));
    }

    // --- cancellation (diagram 05) ---

    @ParameterizedTest
    @EnumSource(value = CampaignStatus.class, names = {"OPEN", "THRESHOLD_REACHED", "CLOSED"})
    void cancelFromActiveOrClosedState(CampaignStatus status) {
        Campaign campaign = campaign();
        setStatus(campaign, status);

        assertThat(campaign.canCancel()).isTrue();
        campaign.cancel();

        assertThat(campaign.getStatus()).isEqualTo(CampaignStatus.CANCELLED);
    }

    @ParameterizedTest
    @EnumSource(value = CampaignStatus.class, names = {"COMPLETED", "CANCELLED"})
    void cancelFromFinalStateIsRejected(CampaignStatus status) {
        Campaign campaign = campaign();
        setStatus(campaign, status);

        assertThat(campaign.canCancel()).isFalse();
        assertThatIllegalStateException().isThrownBy(campaign::cancel);
        assertThat(campaign.getStatus()).isEqualTo(status);
    }

    // --- invariants of 03a ---

    @Test
    void minParticipantsMustBePositive() {
        assertRejected(data(new BigDecimal("42.00"), 0, 20, DEADLINE, PICKUP_TIME, defaultTiers()));
    }

    @Test
    void minParticipantsMustNotExceedMax() {
        assertRejected(data(new BigDecimal("42.00"), 21, 20, DEADLINE, PICKUP_TIME, defaultTiers()));
    }

    @Test
    void atLeastOneTierIsRequired() {
        assertRejected(data(List.of()));
    }

    @Test
    void tierMustNotExceedMaxParticipants() {
        assertRejected(data(List.of(tier(5, "36.00"), tier(21, "32.00"))));
    }

    @Test
    void tiersMustBeAscendingByParticipants() {
        assertRejected(data(List.of(tier(10, "36.00"), tier(5, "32.00"))));
        assertRejected(data(List.of(tier(5, "36.00"), tier(5, "32.00"))));
    }

    @Test
    void tierPricesMustBeDescending() {
        assertRejected(data(List.of(tier(5, "32.00"), tier(10, "36.00"))));
        assertRejected(data(List.of(tier(5, "36.00"), tier(10, "36.00"))));
    }

    @Test
    void tierPriceMustBeBelowBasePrice() {
        assertRejected(data(List.of(tier(5, "42.00"))));
    }

    @Test
    void pickupTimeMustBeAfterDeadline() {
        assertRejected(data(new BigDecimal("42.00"), 3, 20, DEADLINE, DEADLINE, defaultTiers()));
    }

    @Test
    void maxEqualToMinAndTierAtMaxAreAllowed() {
        Campaign campaign = new Campaign(ORGANIZER,
                data(new BigDecimal("42.00"), 10, 10, DEADLINE, PICKUP_TIME, List.of(tier(10, "30.00"))), NOW);

        assertThat(campaign.getMaxParticipants()).isEqualTo(10);
    }

    private static void assertRejected(CampaignData data) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Campaign(ORGANIZER, data, NOW));
    }
}
