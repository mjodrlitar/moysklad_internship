package ru.moysklad.moySkladApi.product.sync;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ContainerPostProcessor;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class ProductSyncKafkaConfig {
    private static final Logger log = LoggerFactory.getLogger(ProductSyncKafkaConfig.class);

    @Bean
    public NewTopic productSyncTopic(
        @Value("${app.kafka.topics.product-sync}") String topic,
        @Value("${app.kafka.topics.partitions:3}") int partitions
    ) {
        return TopicBuilder.name(topic).partitions(partitions).replicas(1).build();
    }

    @Bean
    public NewTopic productCacheRefreshTopic(
        @Value("${app.kafka.topics.product-cache-refresh}") String topic,
        @Value("${app.kafka.topics.partitions:3}") int partitions
    ) {
        return TopicBuilder.name(topic).partitions(partitions).replicas(1).build();
    }

    @Bean
    public NewTopic productSyncDltTopic(@Value("${app.kafka.topics.product-sync-dlt}") String topic) {
        return TopicBuilder.name(topic).partitions(1).replicas(1).build();
    }

    @Bean
    public ContainerPostProcessor<String, String, ConcurrentMessageListenerContainer<String, String>>
        productCacheContainerPostProcessor() {
        //Cache failures are logged after retries. The product remains available through the database fallback.
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(new FixedBackOff(1_000L, 2L));
        errorHandler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class);
        return container -> container.setCommonErrorHandler(errorHandler);
    }

    //spring boot picks this bean up for the default listener container factory.
    //temporary errors (MoySklad is unavailable, 5xx, 429) are retried with exponential backoff,
    //permanent ones (4xx validation errors, broken messages) go to the DLT right away.
    //either way, a message that's given up on ends up in the DLT and its product is marked FAILED
    @Bean
    public DefaultErrorHandler productSyncErrorHandler(
        KafkaTemplate<String, String> kafkaTemplate,
        ProductSyncService syncService,
        ObjectMapper objectMapper,
        @Value("${app.kafka.topics.product-sync-dlt}") String dltTopic,
        @Value("${app.product-sync.retry.max-retries:5}") int maxRetries,
        @Value("${app.product-sync.retry.initial-interval-ms:1000}") long initialIntervalMs,
        @Value("${app.product-sync.retry.max-interval-ms:30000}") long maxIntervalMs
    ) {
        //partition -1 - let kafka choose it
        DeadLetterPublishingRecoverer deadLetter = new DeadLetterPublishingRecoverer(
            kafkaTemplate,
            (record, exception) -> new TopicPartition(dltTopic, -1)
        );
        ConsumerRecordRecoverer recoverer = (record, exception) -> {
            deadLetter.accept(record, exception);
            markFailed(record.value(), syncService, objectMapper);
        };

        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(maxRetries);
        backOff.setInitialInterval(initialIntervalMs);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(maxIntervalMs);

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(recoverer, backOff);
        errorHandler.addNotRetryableExceptions(
            NonRetryableSyncException.class,
            JacksonException.class,
            HttpClientErrorException.class
        );
        //429 is a 4xx too, but rate limiting is exactly what backoff is for
        errorHandler.addRetryableExceptions(HttpClientErrorException.TooManyRequests.class);
        return errorHandler;
    }

    private static void markFailed(Object value, ProductSyncService syncService, ObjectMapper objectMapper) {
        try {
            ProductSyncMessage message = objectMapper.readValue(String.valueOf(value), ProductSyncMessage.class);
            if (message.productId() != null) {
                syncService.markFailed(message.productId());
            }
        } catch (RuntimeException e) {
            log.warn("Could not mark product as FAILED for dead-lettered message {}", value, e);
        }
    }
}
