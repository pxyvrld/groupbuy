package pl.groupbuy.search.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import pl.groupbuy.common.persistence.GeoPoints;
import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.search.service.CampaignSearchService;
import pl.groupbuy.search.service.SearchFilters;

/**
 * Radius search (UC04, UC05, diagram 06a); public, the same result for a guest and a logged-in user.
 * Invalid parameters give 400 {@code VALIDATION_ERROR} with the parameter name.
 */
@RestController
@RequestMapping("/api/campaigns")
public class CampaignSearchController {

    /** Largest page size; protects the database together with the radius limit (NFR09). */
    static final int MAX_PAGE_SIZE = 50;

    private final CampaignSearchService searchService;

    public CampaignSearchController(CampaignSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/nearby")
    public PageDto<CampaignSummaryDto> nearby(@ParameterObject @Valid NearbyQuery query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        return searchService.findNearby(
                GeoPoints.of(query.lat(), query.lng()),
                query.radiusKm() * 1000.0,
                new SearchFilters(query.q(), query.category(), query.sort()),
                page, size);
    }
}
