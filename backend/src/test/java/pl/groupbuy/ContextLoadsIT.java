package pl.groupbuy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class ContextLoadsIT extends IntegrationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoadsWithClockBean() {
        assertThat(context.getBean(Clock.class)).isNotNull();
    }
}
