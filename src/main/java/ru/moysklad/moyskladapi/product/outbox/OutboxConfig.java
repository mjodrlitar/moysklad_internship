package ru.moysklad.moyskladapi.product.outbox;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

//turns on @Scheduled for OutboxRelay
@Configuration
@EnableScheduling
public class OutboxConfig {
}
