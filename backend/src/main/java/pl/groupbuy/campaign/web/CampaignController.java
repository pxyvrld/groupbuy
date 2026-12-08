package pl.groupbuy.campaign.web;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.groups.Default;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.service.CampaignService;

/**
 * Campaign details and the organizer's operations (UC10, UC12, UC13, UC17). The principal set by the JWT
 * filter is the user id; for a guest it is {@code null} (D25).
 */
@RestController
@RequestMapping("/api/campaigns")
public class CampaignController {

    private final CampaignService campaignService;

    public CampaignController(CampaignService campaignService) {
        this.campaignService = campaignService;
    }

    @PostMapping
    public ResponseEntity<CampaignDetailsDto> create(@Valid @RequestBody CampaignRequest request,
            @AuthenticationPrincipal UUID userId) {
        Campaign campaign = campaignService.create(request.toData(), userId);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(campaign.getId()).toUri();
        return ResponseEntity.created(location).body(campaignService.getDetails(campaign.getId(), userId));
    }

    @GetMapping("/{id}")
    public CampaignDetailsDto get(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        return campaignService.getDetails(id, userId);
    }

    @PutMapping("/{id}")
    public CampaignDetailsDto update(@PathVariable UUID id,
            @Validated({Default.class, CampaignRequest.OnUpdate.class}) @RequestBody CampaignRequest request,
            @AuthenticationPrincipal UUID userId) {
        campaignService.update(id, request.toData(), request.version(), userId);
        return campaignService.getDetails(id, userId);
    }

    @PostMapping("/{id}/cancel")
    public CampaignDetailsDto cancel(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        campaignService.cancel(id, userId);
        return campaignService.getDetails(id, userId);
    }

    @PostMapping("/{id}/complete")
    public CampaignDetailsDto complete(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        campaignService.complete(id, userId);
        return campaignService.getDetails(id, userId);
    }
}
