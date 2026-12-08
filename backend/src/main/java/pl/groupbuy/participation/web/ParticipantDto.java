package pl.groupbuy.participation.web;

import java.time.Instant;
import java.util.UUID;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationStatus;

/** Participant on the organizer's list (UC14) and the result of marking pick-up (UC15). */
public record ParticipantDto(
        UUID participationId,
        UUID userId,
        String displayName,
        ParticipationStatus status,
        Instant joinedAt) {

    public static ParticipantDto of(Participation participation) {
        User user = participation.getUser();
        return new ParticipantDto(participation.getId(), user.getId(), user.getDisplayName(),
                participation.getStatus(), participation.getJoinedAt());
    }
}
