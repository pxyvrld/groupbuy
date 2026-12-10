package pl.groupbuy.search.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.IntegrationTest;
import pl.groupbuy.campaign.web.PriceTierDto;
import pl.groupbuy.common.persistence.GeoPoints;
import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.search.web.CampaignSummaryDto;
import pl.groupbuy.search.web.SortKey;

/** Query count of one search page (D15); data rolled back after the test. */
@Transactional
class CampaignSearchServiceIT extends IntegrationTest {

    private static final double LAT = 50.0614;
    private static final double LNG = 19.9366;

    @Autowired
    private CampaignSearchService searchService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void pageNeedsThreeQueriesWhateverTheNumberOfCampaigns() {
        jdbc.update("DELETE FROM campaigns");
        UUID organizerId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name) VALUES (?, ?, 'x', 'Organizator')",
                organizerId, "org-" + organizerId + "@example.com");
        for (int i = 0; i < 6; i++) {
            UUID id = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO campaigns (id, organizer_id, title, category, base_price, min_participants,
                        max_participants, participant_count, deadline, pickup_address, pickup_location, pickup_time)
                    VALUES (?, ?, ?, 'FOOD', 100, 1, 30, ?, now() + interval '3 days', 'Kraków',
                        CAST(ST_SetSRID(ST_MakePoint(?, ?), 4326) AS geography), now() + interval '5 days')""",
                    id, organizerId, "Kampania " + i, i * 4, LNG + i * 0.001, LAT);
            jdbc.update("INSERT INTO price_tiers (id, campaign_id, min_participants, unit_price) VALUES (?, ?, 5, 90)",
                    UUID.randomUUID(), id);
            jdbc.update("INSERT INTO price_tiers (id, campaign_id, min_participants, unit_price) VALUES (?, ?, 10, 80)",
                    UUID.randomUUID(), id);
        }

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        statistics.setStatisticsEnabled(true);
        PageDto<CampaignSummaryDto> page;
        try {
            page = searchService.findNearby(GeoPoints.of(LAT, LNG), 5000,
                    new SearchFilters(null, null, SortKey.DISTANCE), 0, 20);
        } finally {
            statistics.setStatisticsEnabled(false);
        }

        // Page, count(*) and the tiers of the whole page; no query per campaign.
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
        assertThat(page.totalElements()).isEqualTo(6);
        assertThat(page.content()).extracting(CampaignSummaryDto::participantCount)
                .containsExactly(0, 4, 8, 12, 16, 20);
        assertThat(page.content()).extracting(CampaignSummaryDto::currentUnitPrice)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("100"), new BigDecimal("100"), new BigDecimal("90"),
                        new BigDecimal("80"), new BigDecimal("80"), new BigDecimal("80"));
        // Tiers and the next tier come from the same tier query (D33).
        assertThat(page.content()).allSatisfy(summary -> assertThat(summary.priceTiers())
                .extracting(PriceTierDto::minParticipants).containsExactly(5, 10));
        assertThat(page.content()).extracting(summary -> summary.nextTier() == null
                        ? null : summary.nextTier().minParticipants())
                .containsExactly(5, 5, 10, null, null, null);
        assertThat(page.content()).allSatisfy(summary -> assertThat(summary.pickupTime()).isNotNull());
    }
}
