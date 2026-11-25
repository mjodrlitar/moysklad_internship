package ru.moysklad.moySkladApi.product.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.TimeUnit;

//polls outbox_events and publishes them to kafka.
//delivery is at-least-once: if the app dies after kafka has accepted a record but before the row deletion
//is committed, the record is sent again on the next poll - so the consumer has to be idempotent
@Component
@ConditionalOnProperty(name = "app.outbox.relay.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final int batchSize;
    private final long sendTimeoutMs;

    public OutboxRelay(
        OutboxEventRepository repository,
        KafkaTemplate<String, String> kafkaTemplate,
        PlatformTransactionManager transactionManager,
        @Value("${app.outbox.relay.batch-size:50}") int batchSize,
        @Value("${app.outbox.relay.send-timeout-ms:10000}") long sendTimeoutMs
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.batchSize = batchSize;
        this.sendTimeoutMs = sendTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${app.outbox.relay.poll-interval-ms:1000}")
    public void poll() {
        publishPending();
    }

    //returns how many events were published in this run
    public int publishPending() {
        Integer published = transactionTemplate.execute(status -> {
            List<OutboxEvent> batch = repository.lockNextBatch(PageRequest.of(0, batchSize));
            int count = 0;
            for (OutboxEvent event : batch) {
                //stop at the first failure: if kafka is down there's no point to wait for the timeout of every row,
                //and the rows keep their order
                if (!publish(event)) {
                    break;
                }
                //delete only after kafka has confirmed the record, otherwise a crash in between loses the message
                repository.delete(event);
                count++;
            }
            return count;
        });
        return published == null ? 0 : published;
    }

    private boolean publish(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getMessageKey(), event.getPayload())
                .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            event.registerFailure("Interrupted while publishing");
            return false;
        } catch (Exception e) {
            event.registerFailure(e.toString());
            log.warn("Failed to publish outbox event {} to topic {} (attempt {})",
                event.getId(), event.getTopic(), event.getAttempts(), e);
            return false;
        }
    }
}
