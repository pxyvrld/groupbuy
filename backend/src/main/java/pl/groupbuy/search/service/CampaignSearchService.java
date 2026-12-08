package pl.groupbuy.search.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.PriceTier;
import pl.groupbuy.campaign.persistence.PriceTierRepository;
import pl.groupbuy.common.persistence.GeoPoints;
import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.search.persistence.CampaignSearchRepository;
import pl.groupbuy.search.persistence.CampaignSummary;
import pl.groupbuy.search.web.CampaignSummaryDto;

/**
 * Radius search (UC04, UC05, diagram 06a): one query for the page, one {@code count(*)} with the
 * same condition, one query for the tiers of the whole page (D15); the current price uses the rule
 * of {@link Campaign#unitPriceFor(BigDecimal, java.util.Collection, int)}.
 */
@Service
public class CampaignSearchService {

    private final CampaignSearchRepository searchRepository;
    private final PriceTierRepository priceTiers;

    public CampaignSearchService(CampaignSearchRepository searchRepository, PriceTierRepository priceTiers) {
        this.searchRepository = searchRepository;
        this.priceTiers = priceTiers;
    }

    /**
     * Campaigns in state OPEN or THRESHOLD_REACHED whose pickup point lies within {@code radiusM}
     * metres of {@code point}.
     *
     * @param point WGS 84 point (see {@link GeoPoints})
     * @param page  zero-based page number
     */
    @Transactional(readOnly = true)
    public PageDto<CampaignSummaryDto> findNearby(Point point, double radiusM, SearchFilters filters, int page,
            int size) {
        double lng = GeoPoints.lng(point);
        double lat = GeoPoints.lat(point);
        String category = filters.category() == null ? null : filters.category().name();
        String titlePattern = containsPattern(filters.q());

        List<CampaignSummary> rows = searchRepository.findWithinRadius(lng, lat, radiusM, category, titlePattern,
                filters.sort().name(), size, (long) page * size);
        long total = searchRepository.countWithinRadius(lng, lat, radiusM, category, titlePattern);
        Map<UUID, List<PriceTier>> tiers = tiersOf(rows);

        List<CampaignSummaryDto> content = rows.stream()
                .map(row -> CampaignSummaryDto.of(row, Campaign.unitPriceFor(row.getBasePrice(),
                        tiers.getOrDefault(row.getId(), List.of()), row.getParticipantCount())))
                .toList();
        return new PageDto<>(content, page, size, total);
    }

    private Map<UUID, List<PriceTier>> tiersOf(List<CampaignSummary> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = rows.stream().map(CampaignSummary::getId).toList();
        return priceTiers.findByCampaignIdIn(ids).stream()
                .collect(Collectors.groupingBy(PriceTier::getCampaignId));
    }

    /**
     * {@code ILIKE} pattern matching {@code q} anywhere in the title, with {@code %}, {@code _} and
     * the escape character {@code \} taken literally; {@code null} for no filter.
     */
    static String containsPattern(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String escaped = q.strip()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
