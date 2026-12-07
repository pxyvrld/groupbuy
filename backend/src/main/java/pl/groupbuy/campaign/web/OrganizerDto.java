package pl.groupbuy.campaign.web;

import java.util.UUID;

/** Organizer of a campaign as shown to other users (no e-mail). */
public record OrganizerDto(UUID id, String displayName) {
}
