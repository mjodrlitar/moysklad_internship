package ru.moysklad.moyskladapi.product.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.moysklad.moyskladapi.product.outbox.OutboxEvent;
import ru.moysklad.moyskladapi.product.outbox.OutboxEventRepository;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

//Writes product sync and cache refresh events to the outbox.
//nothing goes to kafka here - OutboxRelay does it after the transaction is committed
@Component
public class ProductSyncPublisher {
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final String topic;
    private final String cacheRefreshTopic;

    public ProductSyncPublisher(
        OutboxEventRepository outboxRepository,
        ObjectMapper objectMapper,
        @Value("${app.kafka.topics.product-sync}") String topic,
        @Value("${app.kafka.topics.product-cache-refresh}") String cacheRefreshTopic
    ) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.topic = topic;
        this.cacheRefreshTopic = cacheRefreshTopic;
    }

    //MANDATORY: has to join the transaction that saves the product, otherwise the product and the message
    //wouldn't be committed together - and that's the whole point of the outbox
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID productId, ProductType productType) {
        enqueue(topic, productId, productType);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publishCacheRefresh(UUID productId, ProductType productType) {
        enqueue(cacheRefreshTopic, productId, productType);
    }

    private void enqueue(String topic, UUID productId, ProductType productType) {
        UUID eventId = UUID.randomUUID();
        ProductSyncMessage message = new ProductSyncMessage(eventId, productId, productType, Instant.now());
        outboxRepository.save(OutboxEvent.create(
            eventId,
            topic,
            productId.toString(),
            objectMapper.writeValueAsString(message)
        ));
    }
}
