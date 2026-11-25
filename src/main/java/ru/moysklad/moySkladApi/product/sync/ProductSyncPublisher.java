package ru.moysklad.moySkladApi.product.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.outbox.OutboxEvent;
import ru.moysklad.moySkladApi.product.outbox.OutboxEventRepository;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

//schedules a product for sync by writing a ProductSyncMessage to the outbox.
//nothing goes to kafka here - OutboxRelay does it after the transaction is committed
@Component
public class ProductSyncPublisher {
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final String topic;

    public ProductSyncPublisher(
        OutboxEventRepository outboxRepository,
        ObjectMapper objectMapper,
        @Value("${app.kafka.topics.product-sync}") String topic
    ) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    //MANDATORY: has to join the transaction that saves the product, otherwise the product and the message
    //wouldn't be committed together - and that's the whole point of the outbox
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID productId, ProductType productType) {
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
