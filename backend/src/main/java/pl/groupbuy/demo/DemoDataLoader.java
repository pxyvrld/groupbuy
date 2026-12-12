package pl.groupbuy.demo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import pl.groupbuy.auth.persistence.User;
import pl.groupbuy.auth.persistence.UserRepository;
import pl.groupbuy.auth.service.AuthService;
import pl.groupbuy.campaign.persistence.Campaign;
import pl.groupbuy.campaign.persistence.CampaignData;
import pl.groupbuy.campaign.persistence.CampaignRepository;
import pl.groupbuy.campaign.persistence.CampaignStatus;
import pl.groupbuy.common.persistence.GeoPoints;
import pl.groupbuy.demo.DemoCampaign.Outcome;
import pl.groupbuy.demo.DemoData.DemoUser;
import pl.groupbuy.image.service.ImageService;
import pl.groupbuy.participation.persistence.Participation;
import pl.groupbuy.participation.persistence.ParticipationRepository;

/**
 * Loads the demo data (D43) at startup with the {@code demo} profile, after the Flyway migrations,
 * and only into a database without any account; a restart keeps what is there.
 *
 * <p>Everything is inserted in one transaction through the same code as in normal use: accounts by
 * {@link AuthService#register}, photos by {@link ImageService#upload(byte[], UUID)} (new JPEG in two
 * sizes on the image volume), campaigns by the {@link Campaign} constructor, which checks the
 * invariants of diagram 03a. Participations and state changes use the domain operations
 * ({@code join}, {@code closeAfterDeadline}, {@code complete}, {@code markPickedUp}) with explicit
 * moments, because finished campaigns need joins in the past, while the services always use the
 * current time. Times are offsets from the start, so the demo does not expire with the calendar. If
 * the transaction fails, photo files already written stay on disk without a row; nothing reads them.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    /** Zone of the pick-up hours: the demo campaigns are in Kraków. */
    static final ZoneId ZONE = ZoneId.of("Europe/Warsaw");

    private static final String PHOTO_DIR = "demo/images/";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final AuthService authService;
    private final ImageService imageService;
    private final CampaignRepository campaigns;
    private final ParticipationRepository participations;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public DemoDataLoader(UserRepository users, AuthService authService, ImageService imageService,
            CampaignRepository campaigns, ParticipationRepository participations,
            PlatformTransactionManager transactionManager, Clock clock) {
        this.users = users;
        this.authService = authService;
        this.imageService = imageService;
        this.campaigns = campaigns;
        this.participations = participations;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        load();
    }

    /**
     * Inserts the demo data if the database has no account yet.
     *
     * @return whether the data were inserted
     */
    public boolean load() {
        Boolean loaded = transaction.execute(status -> {
            if (users.count() > 0) {
                return false;
            }
            insert(clock.instant().truncatedTo(ChronoUnit.MICROS));
            return true;
        });
        if (Boolean.TRUE.equals(loaded)) {
            log.info("Demo data loaded: {} accounts, {} campaigns", DemoData.USERS.size(), DemoData.CAMPAIGNS.size());
            return true;
        }
        log.info("Demo data skipped: the database already has accounts");
        return false;
    }

    private void insert(Instant now) {
        Map<String, User> byKey = new HashMap<>();
        List<User> background = new ArrayList<>();
        for (DemoUser demoUser : DemoData.USERS) {
            String password = demoUser.demoAccount() ? DemoData.PASSWORD : randomPassword();
            User user = authService.register(demoUser.email(), demoUser.displayName(), password);
            byKey.put(demoUser.key(), user);
            if (!demoUser.demoAccount()) {
                background.add(user);
            }
        }
        for (int i = 0; i < DemoData.CAMPAIGNS.size(); i++) {
            insertCampaign(DemoData.CAMPAIGNS.get(i), i, now, byKey, background);
        }
    }

    private void insertCampaign(DemoCampaign spec, int index, Instant now, Map<String, User> byKey,
            List<User> background) {
        User organizer = require(byKey, spec.organizer);
        UUID imageId = spec.photo == null ? null
                : imageService.upload(readPhoto(spec.photo), organizer.getId()).getId();
        Instant createdAt = now.minus(spec.createdAgo);
        Instant deadline = now.plus(spec.deadlineIn).truncatedTo(ChronoUnit.HOURS);
        Instant pickupTime = deadline.atZone(ZONE).toLocalDate()
                .plusDays(spec.pickupDaysAfterDeadline)
                .atTime(LocalTime.of(spec.pickupHour, 0))
                .atZone(ZONE).toInstant();
        CampaignData data = new CampaignData(spec.title, spec.description, spec.category, imageId,
                spec.basePrice, spec.minParticipants, spec.maxParticipants, deadline, spec.pickupAddress,
                GeoPoints.of(spec.lat, spec.lng), pickupTime, spec.tiers);
        Campaign campaign = campaigns.save(new Campaign(organizer, data, createdAt));

        List<User> joining = new ArrayList<>();
        spec.participants.forEach(key -> joining.add(require(byKey, key)));
        List<User> others = othersFor(spec, index, organizer, joining, background);
        joining.addAll(others);

        // Joins spread evenly between creation and the earlier of now and the deadline.
        Instant end = (deadline.isBefore(now) ? deadline : now).minus(Duration.ofMinutes(1));
        Duration span = Duration.between(createdAt, end);
        Map<User, Participation> joined = new HashMap<>();
        for (int k = 0; k < joining.size(); k++) {
            Instant joinedAt = createdAt.plus(span.multipliedBy(k + 1).dividedBy(joining.size() + 1))
                    .truncatedTo(ChronoUnit.MICROS);
            User user = joining.get(k);
            joined.put(user, participations.save(campaign.join(user, joinedAt, null)));
        }

        applyOutcome(spec, campaign, joined, byKey, others);
    }

    private static void applyOutcome(DemoCampaign spec, Campaign campaign, Map<User, Participation> joined,
            Map<String, User> byKey, List<User> others) {
        if (spec.outcome == Outcome.ACTIVE) {
            return;
        }
        campaign.closeAfterDeadline();
        if (spec.outcome == Outcome.CANCELLED) {
            expectStatus(spec, campaign, CampaignStatus.CANCELLED);
            return;
        }
        expectStatus(spec, campaign, CampaignStatus.CLOSED);
        spec.pickedUp.forEach(key -> joined.get(require(byKey, key)).markPickedUp());
        others.stream().limit(spec.othersPickedUp).forEach(user -> joined.get(user).markPickedUp());
        if (spec.outcome == Outcome.COMPLETED) {
            campaign.complete();
        }
    }

    /**
     * Background participants of a campaign: other than its organizer and its named participants,
     * starting at a different account for every campaign, so the same people do not join everything.
     */
    private static List<User> othersFor(DemoCampaign spec, int index, User organizer, List<User> named,
            List<User> background) {
        List<User> pool = background.stream()
                .filter(user -> !user.getId().equals(organizer.getId()) && !named.contains(user))
                .toList();
        if (spec.others > pool.size()) {
            throw new IllegalStateException("Demo campaign '" + spec.title + "' wants " + spec.others
                    + " background participants, only " + pool.size() + " available");
        }
        List<User> chosen = new ArrayList<>();
        int start = (index * 5) % pool.size();
        for (int k = 0; k < spec.others; k++) {
            chosen.add(pool.get((start + k) % pool.size()));
        }
        return chosen;
    }

    private static void expectStatus(DemoCampaign spec, Campaign campaign, CampaignStatus expected) {
        if (campaign.getStatus() != expected) {
            throw new IllegalStateException("Demo campaign '" + spec.title + "' ended as " + campaign.getStatus()
                    + " instead of " + expected);
        }
    }

    private static User require(Map<String, User> byKey, String key) {
        User user = byKey.get(key);
        if (user == null) {
            throw new IllegalStateException("Unknown demo account " + key);
        }
        return user;
    }

    private static byte[] readPhoto(String fileName) {
        try {
            return new ClassPathResource(PHOTO_DIR + fileName).getContentAsByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot read demo photo " + fileName, ex);
        }
    }

    /** Background accounts cannot be logged into: their password is random and never stored. */
    private static String randomPassword() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
