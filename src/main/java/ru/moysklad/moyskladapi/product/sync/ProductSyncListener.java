package ru.moysklad.moyskladapi.product.sync;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

//consumes product sync messages. errors are handled by the error handler from ProductSyncKafkaConfig:
//retries with backoff, then the DLT
@Component
public class ProductSyncListener {
    private final ProductSyncService syncService;
    private final ObjectMapper objectMapper;

    public ProductSyncListener(ProductSyncService syncService, ObjectMapper objectMapper) {
        this.syncService = syncService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
        id = "product-sync",
        topics = "${app.kafka.topics.product-sync}",
        groupId = "${app.kafka.product-sync.group-id:moysklad-product-sync}"
    )
    public void onMessage(String payload) {
        syncService.sync(objectMapper.readValue(payload, ProductSyncMessage.class));
    }
}
