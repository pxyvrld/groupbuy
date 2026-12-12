package pl.groupbuy.demo;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import pl.groupbuy.campaign.persistence.CampaignData;
import pl.groupbuy.campaign.persistence.Category;

/**
 * Definition of one demo campaign. Times are offsets from the moment the data are loaded, so the
 * demo does not expire with the calendar (D43). The participants are demo accounts named by key
 * plus a number of background accounts chosen by {@link DemoDataLoader}.
 */
final class DemoCampaign {

    /** What happens to the campaign after the joins, through the domain operations of diagram 05. */
    enum Outcome {
        /** Stays OPEN or THRESHOLD_REACHED, depending on the joins. */
        ACTIVE,
        /** Deadline passed with the minimum reached: {@code closeAfterDeadline()}. */
        CLOSED,
        /** Closed and then completed by the organizer: {@code complete()}. */
        COMPLETED,
        /** Deadline passed below the minimum: {@code closeAfterDeadline()} cancels it. */
        CANCELLED
    }

    final String title;
    final Category category;
    final String organizer;
    String description;
    String photo;
    BigDecimal basePrice;
    int minParticipants;
    int maxParticipants;
    final List<CampaignData.Tier> tiers = new ArrayList<>();
    String pickupAddress;
    double lat;
    double lng;
    Duration createdAgo = Duration.ofDays(3);
    Duration deadlineIn = Duration.ofDays(5);
    int pickupDaysAfterDeadline = 2;
    int pickupHour = 17;
    final List<String> participants = new ArrayList<>();
    int others;
    Outcome outcome = Outcome.ACTIVE;
    final List<String> pickedUp = new ArrayList<>();
    int othersPickedUp;

    private DemoCampaign(String title, Category category, String organizer) {
        this.title = title;
        this.category = category;
        this.organizer = organizer;
    }

    static DemoCampaign of(String title, Category category, String organizer) {
        return new DemoCampaign(title, category, organizer);
    }

    DemoCampaign description(String text) {
        this.description = text;
        return this;
    }

    /** File in {@code classpath:demo/images/}. */
    DemoCampaign photo(String fileName) {
        this.photo = fileName;
        return this;
    }

    DemoCampaign price(String basePrice, int minParticipants, int maxParticipants) {
        this.basePrice = new BigDecimal(basePrice);
        this.minParticipants = minParticipants;
        this.maxParticipants = maxParticipants;
        return this;
    }

    DemoCampaign tier(int minParticipants, String unitPrice) {
        tiers.add(new CampaignData.Tier(minParticipants, new BigDecimal(unitPrice)));
        return this;
    }

    /** Pick-up point; coordinates in the API order (lat, lng). */
    DemoCampaign pickup(String address, double lat, double lng) {
        this.pickupAddress = address;
        this.lat = lat;
        this.lng = lng;
        return this;
    }

    DemoCampaign created(Duration ago) {
        this.createdAgo = ago;
        return this;
    }

    /** Offset of the deadline from now; negative for a campaign whose collection is over. */
    DemoCampaign deadline(Duration in) {
        this.deadlineIn = in;
        return this;
    }

    /** Pick-up on the given day after the deadline, at a full hour (Europe/Warsaw). */
    DemoCampaign pickupAt(int daysAfterDeadline, int hour) {
        this.pickupDaysAfterDeadline = daysAfterDeadline;
        this.pickupHour = hour;
        return this;
    }

    /** Demo accounts joining, by key, before the background accounts. */
    DemoCampaign joined(String... keys) {
        participants.addAll(List.of(keys));
        return this;
    }

    /** Number of background accounts joining. */
    DemoCampaign others(int count) {
        this.others = count;
        return this;
    }

    DemoCampaign outcome(Outcome value) {
        this.outcome = value;
        return this;
    }

    /** Pick-ups marked by the organizer: demo accounts by key and the first background participants. */
    DemoCampaign pickedUp(int othersCount, String... keys) {
        this.othersPickedUp = othersCount;
        pickedUp.addAll(List.of(keys));
        return this;
    }

    static Duration days(long days) {
        return Duration.ofDays(days);
    }

    static Duration hours(long hours) {
        return Duration.ofHours(hours);
    }
}
