package ru.moysklad.moyskladapi.product.sync;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import ru.moysklad.moyskladapi.product.application.strategy.ProductStrategy;
import ru.moysklad.moyskladapi.product.application.strategy.ProductStrategyDispatcher;
import ru.moysklad.moyskladapi.product.integration.moysklad.ProductClient;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;
import ru.moysklad.moyskladapi.product.persistence.entity.ServiceEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.CommonProductRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductSyncServiceTest {
    @Mock
    private CommonProductRepository productRepository;
    @Mock
    private ProductStrategyDispatcher strategyDispatcher;
    @Mock
    private ProductStrategy strategy;
    @Mock
    private ProductClient productClient;
    @Mock
    private ProductSyncPublisher publisher;

    private ProductSyncService syncService;
    private ServiceEntity product;

    @BeforeEach
    void setUp() {
        syncService = new ProductSyncService(
                productRepository, strategyDispatcher, productClient, publisher, mock(PlatformTransactionManager.class)
        );
        product = new ServiceEntity();
        product.setId(UUID.randomUUID());
        product.setName("Delivery");
    }

    @Test
    void createsProductInMoySkladAndStoresItsId() {
        stubPendingProduct();
        when(productClient.findByExternalCode(ProductType.SERVICE, product.getId().toString()))
                .thenReturn(Optional.empty());
        MoySkladApiProductResponse upstream = upstream();
        when(productClient.create(any())).thenReturn(upstream);

        syncService.sync(message());

        ArgumentCaptor<MoySkladApiProductRequest> request = ArgumentCaptor.forClass(MoySkladApiProductRequest.class);
        verify(productClient).create(request.capture());
        assertEquals(product.getId().toString(), request.getValue().getExternalCode());
        assertEquals(upstream.getId(), product.getMoySkladId());
        assertEquals(upstream.getAccountId(), product.getAccountId());
        assertEquals(SyncStatus.SYNCED, product.getSyncStatus());
        verify(publisher).publishCacheRefresh(product.getId(), ProductType.SERVICE);
    }

    @Test
    void reusesEntityAlreadyCreatedInMoySkladByPreviousAttempt() {
        stubPendingProduct();
        MoySkladApiProductResponse existing = upstream();
        when(productClient.findByExternalCode(ProductType.SERVICE, product.getId().toString()))
                .thenReturn(Optional.of(existing));

        syncService.sync(message());

        verify(productClient, never()).create(any());
        assertEquals(existing.getId(), product.getMoySkladId());
        assertEquals(SyncStatus.SYNCED, product.getSyncStatus());
    }

    @Test
    void skipsProductThatIsAlreadySynchronized() {
        product.setMoySkladId(UUID.randomUUID());
        when(productRepository.findForUpdate(product.getId())).thenReturn(Optional.of(product));

        syncService.sync(message());

        verifyNoInteractions(productClient);
    }

    @Test
    void skipsProductThatNoLongerExists() {
        when(productRepository.findForUpdate(product.getId())).thenReturn(Optional.empty());

        syncService.sync(message());

        verifyNoInteractions(productClient);
    }

    @Test
    void rejectsMessageWhoseTypeDoesNotMatchStoredProduct() {
        when(productRepository.findForUpdate(product.getId())).thenReturn(Optional.of(product));
        ProductSyncMessage message =
                new ProductSyncMessage(UUID.randomUUID(), product.getId(), ProductType.BUNDLE, Instant.now());

        assertThrows(NonRetryableSyncException.class, () -> syncService.sync(message));
        verifyNoInteractions(productClient);
    }

    @Test
    void rejectsMessageWithoutProductId() {
        ProductSyncMessage message = new ProductSyncMessage(UUID.randomUUID(), null, ProductType.SERVICE, Instant.now());

        assertThrows(NonRetryableSyncException.class, () -> syncService.sync(message));
        verifyNoInteractions(productRepository, productClient);
    }

    @Test
    void failsWithoutTouchingProductWhenMoySkladOmitsId() {
        stubPendingProduct();
        when(productClient.findByExternalCode(any(), any())).thenReturn(Optional.empty());
        when(productClient.create(any())).thenReturn(new MoySkladApiProductResponse.ServiceResponse());

        assertThrows(IllegalStateException.class, () -> syncService.sync(message()));
        assertNull(product.getMoySkladId());
        assertEquals(SyncStatus.PENDING, product.getSyncStatus());
    }

    @Test
    void marksUnsynchronizedProductAsFailed() {
        when(productRepository.findForUpdate(product.getId())).thenReturn(Optional.of(product));

        syncService.markFailed(product.getId());

        assertEquals(SyncStatus.FAILED, product.getSyncStatus());
    }

    private void stubPendingProduct() {
        when(productRepository.findForUpdate(product.getId())).thenReturn(Optional.of(product));
        when(strategyDispatcher.strategyFor(ProductType.SERVICE)).thenReturn(strategy);
        when(strategy.toMoySkladRequest(product)).thenReturn(
                new MoySkladApiProductRequest.ServiceRequest("Delivery", null, null, null)
        );
    }

    private ProductSyncMessage message() {
        return new ProductSyncMessage(UUID.randomUUID(), product.getId(), ProductType.SERVICE, Instant.now());
    }

    private static MoySkladApiProductResponse upstream() {
        MoySkladApiProductResponse.ServiceResponse response = new MoySkladApiProductResponse.ServiceResponse();
        response.setId(UUID.randomUUID());
        response.setAccountId(UUID.randomUUID());
        return response;
    }
}
