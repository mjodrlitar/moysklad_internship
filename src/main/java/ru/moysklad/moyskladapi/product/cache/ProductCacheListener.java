package ru.moysklad.moyskladapi.product.cache;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.moysklad.moyskladapi.product.application.ProductService;
import ru.moysklad.moyskladapi.product.sync.ProductSyncMessage;
import tools.jackson.databind.ObjectMapper;

@Component
public class ProductCacheListener {
    private final ProductService productService;
    private final ObjectMapper objectMapper;

    public ProductCacheListener(ProductService productService, ObjectMapper objectMapper) {
        this.productService = productService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
        id = "product-cache",
        topics = {"${app.kafka.topics.product-sync}", "${app.kafka.topics.product-cache-refresh}"},
        groupId = "${app.kafka.product-cache.group-id:moysklad-product-cache}",
        containerPostProcessor = "productCacheContainerPostProcessor"
    )
    public void onMessage(String payload) {
        ProductSyncMessage message = objectMapper.readValue(payload, ProductSyncMessage.class);
        if (message == null || message.productId() == null || message.productType() == null) {
            throw new IllegalArgumentException("Product cache message must contain productId and productType");
        }
        productService.warmCache(message.productId(), message.productType());
    }
}
