package pl.groupbuy.campaign.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on {@code @Scheduled} tasks unless {@value #ENABLED_PROPERTY} is {@code false} (D10). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = SchedulingConfig.ENABLED_PROPERTY, havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {

    public static final String ENABLED_PROPERTY = "groupbuy.scheduler.enabled";
}
