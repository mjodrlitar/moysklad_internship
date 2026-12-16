package ru.moysklad.moyskladapi.product.sync;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import ru.moysklad.moyskladapi.product.api.dto.AlcoholicProductData;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.application.ProductService;
import ru.moysklad.moyskladapi.product.cache.ProductCacheRepository;
import ru.moysklad.moyskladapi.product.integration.moysklad.ProductClient;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductResponse;
import ru.moysklad.moyskladapi.product.outbox.OutboxEventRepository;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//the whole outbox flow on an embedded kafka: create -> outbox row -> relay -> kafka -> listener
//-> (mocked) MoySklad -> id saved locally
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:product_sync_it;DB_CLOSE_DELAY=-1",
    "spring.kafka.listener.auto-startup=true",
    "spring.kafka.consumer.auto-offset-reset=earliest",
    "app.outbox.relay.enabled=true",
    "app.outbox.relay.poll-interval-ms=100",
    "app.product-sync.retry.max-retries=2",
    "app.product-sync.retry.initial-interval-ms=50",
    "app.product-sync.retry.max-interval-ms=100"
})
@EmbeddedKafka(
    partitions = 1,
    topics = {"test.product-sync", "test.product-sync.dlt", "test.product-cache-refresh"},
    bootstrapServersProperty = "spring.kafka.bootstrap-servers"
)
class ProductSyncIntegrationTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    private ProductService productService;
    @Autowired
    private CommonProductRepository productRepository;
    @Autowired
    private OutboxEventRepository outboxRepository;
    @Autowired
    private EmbeddedKafkaBroker broker;

    @MockitoBean
    private ProductClient productClient;
    @MockitoBean
    private ProductCacheRepository cache;

    @Test
    void refreshesCachedServiceAfterCommittingItsMoySkladId() {
        UUID moySkladId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        when(productClient.findByExternalCode(eq(ProductType.SERVICE), any())).thenReturn(Optional.empty());
        CountDownLatch finishCreate = new CountDownLatch(1);
        when(productClient.create(any())).thenAnswer(invocation -> {
            if (!finishCreate.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the initial cache write");
            }
            return upstream(moySkladId, accountId);
        });

        ProductResponse created = productService.create(
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN)
        );

        try {
            assertEquals(SyncStatus.PENDING, created.getSyncStatus());
            await().atMost(TIMEOUT).untilAsserted(() -> verify(cache).save(argThat(snapshot ->
                snapshot instanceof ProductResponse.ServiceResponse
                    && created.getId().equals(snapshot.getId())
                    && snapshot.getSyncStatus() == SyncStatus.PENDING
                    && snapshot.getMoySkladId() == null
            )));
        } finally {
            finishCreate.countDown();
        }
        await().atMost(TIMEOUT).untilAsserted(() -> {
            ProductEntity product = productRepository.findById(created.getId()).orElseThrow();
            assertEquals(SyncStatus.SYNCED, product.getSyncStatus());
            assertEquals(moySkladId, product.getMoySkladId());
            assertEquals(accountId, product.getAccountId());
        });
        await().atMost(TIMEOUT).untilAsserted(() -> verify(cache).save(argThat(snapshot ->
            snapshot instanceof ProductResponse.ServiceResponse
                && created.getId().equals(snapshot.getId())
            && snapshot.getSyncStatus() == SyncStatus.SYNCED
            && moySkladId.equals(snapshot.getMoySkladId())
        )));
        await().atMost(TIMEOUT).until(() -> outboxRepository.count() == 0);
    }

    @Test
    void retriesCachingAGoodWhenRedisIsTemporarilyUnavailable() {
        UUID moySkladId = UUID.randomUUID();
        MoySkladApiProductResponse upstream = new MoySkladApiProductResponse.GoodResponse();
        upstream.setId(moySkladId);
        when(productClient.findByExternalCode(eq(ProductType.PRODUCT), any()))
            .thenReturn(Optional.of(upstream));
        doThrow(new RedisConnectionFailureException("Redis unavailable"))
            .doNothing()
            .when(cache).save(any(ProductResponse.GoodResponse.class));

        ProductResponse created = productService.create(
            new ProductRequest.GoodRequest("Wine", null, BigDecimal.TEN, 1.0, 0.75,
                new AlcoholicProductData(true, 401, 12.5, 0.75))
        );

        await().atMost(TIMEOUT).untilAsserted(() -> verify(cache, atLeast(2)).save(argThat(snapshot ->
            snapshot instanceof ProductResponse.GoodResponse good
                && created.getId().equals(good.getId())
                && Double.valueOf(0.75).equals(good.getVolume())
        )));
        await().atMost(TIMEOUT).untilAsserted(() -> {
            ProductEntity product = productRepository.findById(created.getId()).orElseThrow();
            assertEquals(SyncStatus.SYNCED, product.getSyncStatus());
            assertEquals(moySkladId, product.getMoySkladId());
        });
    }

    @Test
    void marksProductFailedAndDeadLettersMessageWhenMoySkladRejectsIt() {
        when(productClient.findByExternalCode(eq(ProductType.SERVICE), any())).thenReturn(Optional.empty());
        when(productClient.create(any())).thenThrow(
            HttpClientErrorException.create(HttpStatus.BAD_REQUEST, "Bad Request", null, null, null)
        );

        ProductResponse created = productService.create(
            new ProductRequest.ServiceRequest("Broken", null, BigDecimal.ONE)
        );

        await().atMost(TIMEOUT).untilAsserted(() -> {
            ProductEntity product = productRepository.findById(created.getId()).orElseThrow();
            assertEquals(SyncStatus.FAILED, product.getSyncStatus());
            assertNull(product.getMoySkladId());
        });
        //a 4xx from MoySklad isn't retryable: exactly one attempt, then straight to the DLT
        verify(productClient, times(1)).create(any());

        Map<String, Object> props = KafkaTestUtils.consumerProps(broker, "dlt-reader", false);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(
            props, new StringDeserializer(), new StringDeserializer()
        ).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "test.product-sync.dlt");
            ConsumerRecord<String, String> dead = KafkaTestUtils.getSingleRecord(consumer, "test.product-sync.dlt", TIMEOUT);
            assertEquals(created.getId().toString(), dead.key());
            assertTrue(dead.value().contains(created.getId().toString()));
        }
    }

    private static MoySkladApiProductResponse upstream(UUID id, UUID accountId) {
        MoySkladApiProductResponse.ServiceResponse response = new MoySkladApiProductResponse.ServiceResponse();
        response.setId(id);
        response.setAccountId(accountId);
        return response;
    }
}
