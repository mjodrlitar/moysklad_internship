package ru.moysklad.moyskladapi.product.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.moysklad.moyskladapi.product.api.dto.AlcoholicProductData;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertThrows;

//only Redis and Jackson are needed; this context does not start JPA, Kafka or the outbox relay
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@ImportAutoConfiguration({DataRedisAutoConfiguration.class, JacksonAutoConfiguration.class})
@SpringBootTest(
    classes = ProductCacheRepository.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
        "app.product-cache.ttl=5m",
        "spring.data.redis.connect-timeout=2s",
        "spring.data.redis.timeout=1s"
    }
)
class ProductCacheRepositoryIntegrationTest {
    @Container
    private static final GenericContainer<?> redis = new GenericContainer<>("redis:8.10.3-alpine")
        .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    private ProductCacheRepository cache;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void storesGoodAsJsonWithAllFieldsAndConfiguredTtl() {
        ProductResponse.GoodResponse product = new ProductResponse.GoodResponse(
            UUID.randomUUID(), "Вино", "Описание товара", new BigDecimal("12345678901234567890.1234"),
            1.2, 0.75, new AlcoholicProductData(true, 401, 12.5, 0.75)
        );
        product.setSyncStatus(SyncStatus.PENDING);

        cache.save(product);

        assertThat(cache.findById(product.getId()).orElseThrow())
            .isInstanceOf(ProductResponse.GoodResponse.class)
            .usingRecursiveComparison().isEqualTo(product);
        assertThat(redisTemplate.opsForValue().get(key(product.getId())))
            .startsWith("{").contains("\"type\":\"PRODUCT\"");
        assertThat(redisTemplate.getExpire(key(product.getId()))).isBetween(1L, 300L);
    }

    @Test
    void storesServiceWithNullableFields() {
        ProductResponse.ServiceResponse service = service();
        service.setSyncStatus(SyncStatus.SYNCED);

        cache.save(service);

        assertThat(cache.findById(service.getId()).orElseThrow())
            .isInstanceOf(ProductResponse.ServiceResponse.class)
            .usingRecursiveComparison().isEqualTo(service);
    }

    @Test
    void missingKeyIsACacheMiss() {
        assertThat(cache.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void repeatedSaveReplacesSnapshotAndSetsTtlAgain() {
        ProductResponse.ServiceResponse service = service();
        cache.save(service);
        redisTemplate.persist(key(service.getId()));
        service.setName("Updated service");
        service.setSyncStatus(SyncStatus.SYNCED);
        service.setMoySkladId(UUID.randomUUID());

        cache.save(service);

        assertThat(cache.findById(service.getId()).orElseThrow())
            .usingRecursiveComparison().isEqualTo(service);
        assertThat(redisTemplate.getExpire(key(service.getId()))).isBetween(1L, 300L);
    }

    @Test
    void latePendingSnapshotDoesNotOverwriteMoySkladId() {
        ProductResponse.ServiceResponse pending = service();
        pending.setSyncStatus(SyncStatus.PENDING);
        ProductResponse.ServiceResponse synced = new ProductResponse.ServiceResponse(
            pending.getId(), pending.getName(), pending.getDescription(), pending.getPrice()
        );
        synced.setSyncStatus(SyncStatus.SYNCED);
        synced.setMoySkladId(UUID.randomUUID());

        cache.save(pending);
        cache.save(synced);
        cache.save(pending);

        assertThat(cache.findById(pending.getId()).orElseThrow())
            .usingRecursiveComparison().isEqualTo(synced);
    }

    @Test
    void deletionIsSafeToRepeatAndDoesNotAffectOtherProducts() {
        ProductResponse.ServiceResponse removed = service();
        ProductResponse.ServiceResponse retained = service();
        cache.save(removed);
        cache.save(retained);

        cache.deleteById(removed.getId());
        cache.deleteById(removed.getId());

        assertThat(cache.findById(removed.getId())).isEmpty();
        assertThat(cache.findById(retained.getId())).isPresent();
    }

    @Test
    void expiredKeyBecomesACacheMiss() {
        ProductCacheRepository shortLivedCache = new ProductCacheRepository(
            redisTemplate, objectMapper, Duration.ofSeconds(2)
        );
        ProductResponse.ServiceResponse service = service();

        shortLivedCache.save(service);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
            assertThat(shortLivedCache.findById(service.getId())).isEmpty());
    }

    @Test
    void rejectsUnsupportedOrMismatchedTypesBeforeWriting() {
        ProductResponse.BundleResponse bundle = new ProductResponse.BundleResponse(
            UUID.randomUUID(), "Bundle", null, BigDecimal.TEN, List.of()
        );
        ProductResponse.ServiceResponse mismatched = service();
        mismatched.setType(ProductType.PRODUCT);

        assertThrows(IllegalArgumentException.class, () -> cache.save(bundle));
        assertThrows(IllegalArgumentException.class, () -> cache.save(mismatched));
        assertThat(redisTemplate.hasKey(key(bundle.getId()))).isFalse();
        assertThat(redisTemplate.hasKey(key(mismatched.getId()))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void rejectsNonPositiveTtl(long millis) {
        assertThrows(IllegalArgumentException.class, () ->
            new ProductCacheRepository(redisTemplate, objectMapper, Duration.ofMillis(millis)));
    }

    @Test
    void malformedJsonIsReportedToTheCaller() {
        UUID id = UUID.randomUUID();
        redisTemplate.opsForValue().set(key(id), "{broken-json", Duration.ofMinutes(1));

        assertThrows(JacksonException.class, () -> cache.findById(id));
    }

    @Test
    void doesNotReturnAnotherProductsSnapshot() {
        UUID requestedId = UUID.randomUUID();
        redisTemplate.opsForValue().set(key(requestedId), objectMapper.writeValueAsString(service()),
            Duration.ofMinutes(1));

        assertThrows(IllegalStateException.class, () -> cache.findById(requestedId));
    }

    private static ProductResponse.ServiceResponse service() {
        return new ProductResponse.ServiceResponse(UUID.randomUUID(), "Доставка", null, new BigDecimal("450.00"));
    }

    private static String key(UUID id) {
        return "products:v2:" + id;
    }
}
