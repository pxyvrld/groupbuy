package pl.groupbuy.campaign.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class CampaignDeadlineSchedulerTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");

    private final CampaignService campaignService = mock(CampaignService.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(CampaignService.class, () -> campaignService)
            .withBean(Clock.class, () -> Clock.fixed(NOW, ZoneOffset.UTC))
            .withUserConfiguration(SchedulingConfig.class, CampaignDeadlineScheduler.class);

    @Test
    void callsBatchesWithSameNowUntilEmpty() {
        when(campaignService.closeExpiredBatch(NOW, 100)).thenReturn(100, 100, 50, 0);

        int closed = new CampaignDeadlineScheduler(campaignService, Clock.fixed(NOW, ZoneOffset.UTC)).closeExpired();

        assertThat(closed).isEqualTo(250);
        InOrder order = inOrder(campaignService);
        order.verify(campaignService, times(4)).closeExpiredBatch(NOW, 100);
        order.verifyNoMoreInteractions();
    }

    @Test
    void enabledByDefault() {
        contextRunner.run(context -> assertThat(context).hasSingleBean(CampaignDeadlineScheduler.class));
    }

    @Test
    void disabledByProperty() {
        contextRunner.withPropertyValues("groupbuy.scheduler.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(CampaignDeadlineScheduler.class));
    }
}
