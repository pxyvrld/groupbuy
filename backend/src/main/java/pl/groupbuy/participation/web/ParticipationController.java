package pl.groupbuy.participation.web;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pl.groupbuy.common.web.PageDto;
import pl.groupbuy.participation.service.ParticipationService;

/**
 * Joining, leaving and pick-up (UC07, UC08, UC14, UC15), the caller's participations (UC09) and
 * what they saved (D38).
 * Every endpoint requires a token; the principal set by the JWT filter is the user id.
 */
@RestController
public class ParticipationController {

    private final ParticipationService participationService;

    public ParticipationController(ParticipationService participationService) {
        this.participationService = participationService;
    }

    @PostMapping("/api/campaigns/{id}/participations")
    @ResponseStatus(HttpStatus.CREATED)
    public ParticipationDto join(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        return participationService.join(id, userId);
    }

    @DeleteMapping("/api/campaigns/{id}/participations/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        participationService.leave(id, userId);
    }

    @PostMapping("/api/campaigns/{id}/participations/{pid}/picked-up")
    public ParticipantDto markPickedUp(@PathVariable UUID id, @PathVariable UUID pid,
            @AuthenticationPrincipal UUID userId) {
        return participationService.markPickedUp(id, pid, userId);
    }

    @GetMapping("/api/campaigns/{id}/participants")
    public List<ParticipantDto> participants(@PathVariable UUID id, @AuthenticationPrincipal UUID userId) {
        return participationService.listParticipants(id, userId);
    }

    @GetMapping("/api/me/participations")
    public PageDto<ParticipationDto> myParticipations(@AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageDto.MAX_SIZE) int size) {
        return participationService.myParticipations(userId, page, size);
    }

    @GetMapping("/api/me/savings")
    public SavingsDto mySavings(@AuthenticationPrincipal UUID userId) {
        return participationService.mySavings(userId);
    }
}
