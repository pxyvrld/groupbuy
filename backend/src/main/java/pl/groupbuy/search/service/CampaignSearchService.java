package pl.groupbuy.search.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.locationtech.jts.geom.Point;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignRepository;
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
    private final CampaignRepository campaigns;
    private final PriceTierRepository priceTiers;

    public CampaignSearchService(CampaignSearchRepository searchRepository, CampaignRepository campaigns,
            PriceTierRepository priceTiers) {
        this.searchRepository = searchRepository;
        this.campaigns = campaigns;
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
        Map<UUID, List<PriceTier>> tiers = tiersOf(rows.stream().map(CampaignSummary::getId).toList());

        List<CampaignSummaryDto> content = rows.stream()
                .map(row -> CampaignSummaryDto.of(row, Campaign.unitPriceFor(row.getBasePrice(),
                        tiers.getOrDefault(row.getId(), List.of()), row.getParticipantCount())))
                .toList();
        return new PageDto<>(content, page, size, total);
    }

    /**
     * The organizer's campaigns in every state (FR17), newest first, without distance. Tiers of the
     * whole page come from one query (D15).
     */
    @Transactional(readOnly = true)
    public PageDto<CampaignSummaryDto> myCampaigns(UUID organizerId, int page, int size) {
        Page<Campaign> result = campaigns.findByOrganizerId(organizerId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        Map<UUID, List<PriceTier>> tiers = tiersOf(result.getContent().stream().map(Campaign::getId).toList());
        List<CampaignSummaryDto> content = result.getContent().stream()
                .map(campaign -> CampaignSummaryDto.of(campaign, Campaign.unitPriceFor(campaign.getBasePrice(),
                        tiers.getOrDefault(campaign.getId(), List.of()), campaign.getParticipantCount())))
                .toList();
        return new PageDto<>(content, page, size, result.getTotalElements());
    }

    private Map<UUID, List<PriceTier>> tiersOf(List<UUID> campaignIds) {
        if (campaignIds.isEmpty()) {
            return Map.of();
        }
        return priceTiers.findByCampaignIdIn(campaignIds).stream()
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
