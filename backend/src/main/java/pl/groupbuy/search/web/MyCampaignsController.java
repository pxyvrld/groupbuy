package pl.groupbuy.search.web;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.search.service.CampaignSearchService;

/**
 * The caller's campaigns as organizer, in every state (FR17). Here rather than in {@code campaign},
 * because the items are {@link CampaignSummaryDto} like the search results.
 */
@RestController
public class MyCampaignsController {

    private final CampaignSearchService searchService;

    public MyCampaignsController(CampaignSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/api/me/campaigns")
    public PageDto<CampaignSummaryDto> myCampaigns(@AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageDto.MAX_SIZE) int size) {
        return searchService.myCampaigns(userId, page, size);
    }
}
