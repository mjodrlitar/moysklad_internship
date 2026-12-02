package ru.moysklad.moySkladApi.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.cache.ProductCacheRepository;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.CommonProductRepository;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;
import ru.moysklad.moySkladApi.product.sync.ProductSyncPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductStrategyDispatcher strategyDispatcher;
    @Mock
    private ProductSyncPublisher syncPublisher;

    @Mock
    private ProductCacheRepository cache;
    @Mock
    private CommonProductRepository productRepository;
    @Mock
    private PlatformTransactionManager transactionManager;

    @InjectMocks
    private ProductService productService;

    @BeforeEach
    void configureReadTransaction() {
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
            .thenReturn(new SimpleTransactionStatus());
        doNothing().when(transactionManager).commit(any());
        doNothing().when(transactionManager).rollback(any());
    }

    @Test
    void createSavesThroughStrategyAndSchedulesSync() {
        UUID id = UUID.randomUUID();
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ProductResponse response =
                new ProductResponse.ServiceResponse(id, "Delivery", "Delivery service", BigDecimal.TEN);
        when(strategyDispatcher.apply(request)).thenReturn(response);

        assertSame(response, productService.create(request));

        verify(strategyDispatcher).apply(request);
        verify(syncPublisher).publish(id, ProductType.SERVICE);
    }

    @Test
    void createRejectsNullRequestBeforeDispatching() {
        assertThrows(IllegalArgumentException.class, () -> productService.create(null));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }

    @Test
    void createRejectsRequestWithoutTypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(null);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }

    @Test
    void createRejectsRequestWithMismatchedSubtypeBeforeDispatching() {
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        request.setType(ProductType.PRODUCT);

        assertThrows(IllegalArgumentException.class, () -> productService.create(request));
        verifyNoInteractions(strategyDispatcher, syncPublisher);
    }

    @Test
    void cacheHitDoesNotLoadFromDatabaseOrRefreshTtl() {
        ProductResponse product = service();
        when(cache.findById(product.getId())).thenReturn(Optional.of(product));

        assertSame(product, productService.findById(product.getId()));

        verifyNoInteractions(productRepository, strategyDispatcher);
        verify(cache, never()).save(any());
    }

    @Test
    void cacheMissLoadsAndCachesDatabaseSnapshot() {
        ProductResponse product = service();
        stubDatabaseSnapshot(product);

        assertThat(productService.findById(product.getId())).usingRecursiveComparison().isEqualTo(product);

        verify(cache).save(any(ProductResponse.class));
    }

    @Test
    void unavailableRedisDoesNotPreventDatabaseRead() {
        ProductResponse product = service();
        when(cache.findById(product.getId())).thenThrow(new RedisConnectionFailureException("Redis unavailable"));
        stubDatabaseSnapshot(product);
        doThrow(new RedisConnectionFailureException("Redis unavailable"))
            .when(cache).save(any(ProductResponse.class));

        assertThat(productService.findById(product.getId())).usingRecursiveComparison().isEqualTo(product);
    }

    @Test
    void invalidCachedSnapshotIsReplacedWithDatabaseSnapshot() {
        ProductResponse product = service();
        when(cache.findById(product.getId())).thenThrow(new IllegalStateException("Cached id mismatch"));
        stubDatabaseSnapshot(product);

        assertThat(productService.findById(product.getId())).usingRecursiveComparison().isEqualTo(product);

        verify(cache).save(any(ProductResponse.class));
    }

    @Test
    void failedCacheWriteDoesNotDiscardDatabaseResponse() {
        ProductResponse product = service();
        stubDatabaseSnapshot(product);
        doThrow(new RedisConnectionFailureException("Write failed"))
            .when(cache).save(any(ProductResponse.class));

        assertThat(productService.findById(product.getId())).usingRecursiveComparison().isEqualTo(product);
    }

    @Test
    void missingProductReturnsNotFoundAndIsNotCached() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> productService.findById(UUID.randomUUID()));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(cache, never()).save(any());
    }

    @Test
    void databaseErrorsPropagateInsteadOfBecomingNotFound() {
        UUID id = UUID.randomUUID();
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("Database unavailable");
        when(productRepository.findById(id)).thenThrow(failure);

        assertSame(failure, assertThrows(DataAccessResourceFailureException.class, () -> productService.findById(id)));
        verify(cache, never()).save(any());
    }

    @Test
    void bundleIsReturnedWithoutCaching() {
        ProductResponse bundle = new ProductResponse.BundleResponse(
            UUID.randomUUID(), "Kit", null, BigDecimal.TEN, List.of());
        stubDatabaseSnapshot(bundle);

        assertThat(productService.findById(bundle.getId())).usingRecursiveComparison().isEqualTo(bundle);

        verify(cache, never()).save(any());
    }

    private static ProductResponse service() {
        return new ProductResponse.ServiceResponse(UUID.randomUUID(), "Delivery", null, BigDecimal.TEN);
    }

    private void stubDatabaseSnapshot(ProductResponse response) {
        ProductEntity entity = response instanceof ProductResponse.BundleResponse ? new BundleEntity() : new ServiceEntity();
        entity.setId(response.getId());
        entity.setName(response.getName());
        entity.setDescription(response.getDescription());
        entity.setPrice(response.getPrice());
        when(productRepository.findById(response.getId())).thenReturn(Optional.of(entity));
        when(strategyDispatcher.toResponse(entity)).thenReturn(response);
    }
}
