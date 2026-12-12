package pl.groupbuy.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.persistence.UserRepository;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignRepository;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.campaign.persistence.Category;
import pl.groupbuy.image.service.ImageStorage;
import pl.groupbuy.image.service.ImageStorage.Variant;
import pl.groupbuy.participation.service.ParticipationService;
import pl.groupbuy.participation.web.SavingsDto;

/**
 * Demo data (D43), loaded at startup of a context with the {@code demo} profile (its own database
 * container, separate from the other integration tests).
 */
@ActiveProfiles("demo")
class DemoDataIT extends IntegrationTest {

    @Autowired
    private DemoDataLoader loader;

    @Autowired
    private UserRepository users;

    @Autowired
    private CampaignRepository campaigns;

    @Autowired
    private ParticipationService participationService;

    @Autowired
    private ImageStorage storage;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @Test
    void loadsAccountsAndCampaignsOfEveryCategory() {
        assertThat(users.count()).isEqualTo(DemoData.USERS.size()).isEqualTo(18);
        List<Campaign> all = campaigns.findAll();
        assertThat(all).hasSize(DemoData.CAMPAIGNS.size()).hasSizeGreaterThanOrEqualTo(30);
        assertThat(all).extracting(Campaign::getCategory).containsAll(EnumSet.allOf(Category.class));
        assertThat(all).filteredOn(campaign -> campaign.getImageId() != null).hasSize(14);
    }

    @Test
    void demoAccountsHaveTheDocumentedPassword() {
        for (String email : List.of("organizator@groupbuy.test", "uczestnik@groupbuy.test",
                "uczestniczka@groupbuy.test")) {
            User user = users.findByEmail(email).orElseThrow();
            assertThat(passwordEncoder.matches(DemoData.PASSWORD, user.getPasswordHash())).as(email).isTrue();
        }
        User background = users.findByEmail("sasiad.anna@groupbuy.test").orElseThrow();
        assertThat(passwordEncoder.matches(DemoData.PASSWORD, background.getPasswordHash())).isFalse();
    }

    @Test
    void hasOneCampaignInEachFinishedStateAndTheRestCollecting() {
        Map<CampaignStatus, Long> byStatus = campaigns.findAll().stream()
                .collect(Collectors.groupingBy(Campaign::getStatus, Collectors.counting()));
        assertThat(byStatus.get(CampaignStatus.CLOSED)).isEqualTo(1);
        assertThat(byStatus.get(CampaignStatus.COMPLETED)).isEqualTo(1);
        assertThat(byStatus.get(CampaignStatus.CANCELLED)).isEqualTo(1);
        assertThat(byStatus.get(CampaignStatus.OPEN) + byStatus.get(CampaignStatus.THRESHOLD_REACHED))
                .isEqualTo(DemoData.CAMPAIGNS.size() - 3);
    }

    @Test
    void participantCountMatchesCountedParticipations() {
        Integer mismatches = jdbc.queryForObject("""
                SELECT count(*) FROM campaigns c
                WHERE c.participant_count <> (SELECT count(*) FROM participations p
                    WHERE p.campaign_id = c.id AND p.status IN ('ACTIVE', 'PICKED_UP'))
                """, Integer.class);
        assertThat(mismatches).isZero();
        Integer pickedUp = jdbc.queryForObject(
                "SELECT count(*) FROM participations WHERE status = 'PICKED_UP'", Integer.class);
        assertThat(pickedUp).isPositive();
    }

    @Test
    @Transactional(readOnly = true)
    void collectingCampaignsShowEveryBadgeAndTheLastTier() {
        Instant now = clock.instant();
        List<Campaign> collecting = campaigns.findAll().stream()
                .filter(campaign -> CampaignStatus.ACTIVE.contains(campaign.getStatus()))
                .toList();
        assertThat(collecting).allMatch(campaign -> campaign.getDeadline().isAfter(now));
        // "Ostatnia doba": less than 24 h to the deadline.
        assertThat(collecting).filteredOn(campaign -> campaign.getDeadline().isBefore(now.plus(Duration.ofDays(1))))
                .hasSize(1);
        // "Nowa": created less than 24 h ago.
        assertThat(collecting).filteredOn(campaign -> campaign.getCreatedAt().isAfter(now.minus(Duration.ofDays(1))))
                .hasSizeGreaterThanOrEqualTo(3);
        // "Prawie próg": 1–2 people to the minimum or to the next tier.
        assertThat(collecting).filteredOn(campaign -> {
            int needed = peopleToNextGoal(campaign);
            return needed >= 1 && needed <= 2;
        }).hasSizeGreaterThanOrEqualTo(3);
        assertThat(collecting).filteredOn(campaign -> campaign.nextTier().isEmpty()
                && campaign.getPriceTiers().size() > 1).isNotEmpty();
    }

    @Test
    void storesBothVersionsOfEveryPhotoOnDisk() {
        List<UUID> imageIds = campaigns.findAll().stream().map(Campaign::getImageId)
                .filter(id -> id != null).toList();
        assertThat(imageIds).isNotEmpty().allSatisfy(id -> {
            assertThat(Files.isRegularFile(storage.path(id, Variant.FULL))).isTrue();
            assertThat(Files.isRegularFile(storage.path(id, Variant.THUMBNAIL))).isTrue();
        });
    }

    @Test
    void participantSavedInTheClosedAndTheCompletedCampaign() {
        User participant = users.findByEmail("uczestnik@groupbuy.test").orElseThrow();
        SavingsDto savings = participationService.mySavings(participant.getId());
        // Honey 45 - 39 and eggs 36 - 28.
        assertThat(savings.totalSaved()).isEqualByComparingTo(new BigDecimal("14.00"));
        assertThat(savings.campaignsCount()).isEqualTo(2);
    }

    @Test
    void loadingAgainChangesNothing() {
        long usersBefore = users.count();
        long campaignsBefore = campaigns.count();
        assertThat(loader.load()).isFalse();
        assertThat(users.count()).isEqualTo(usersBefore);
        assertThat(campaigns.count()).isEqualTo(campaignsBefore);
    }

    /** As {@code peopleToNextGoal} in the frontend: the minimum first, then the next tier; 0 when none. */
    private static int peopleToNextGoal(Campaign campaign) {
        int toMinimum = campaign.getMinParticipants() - campaign.getParticipantCount();
        if (toMinimum > 0) {
            return toMinimum;
        }
        return campaign.nextTier().map(tier -> tier.getMinParticipants() - campaign.getParticipantCount()).orElse(0);
    }
}
