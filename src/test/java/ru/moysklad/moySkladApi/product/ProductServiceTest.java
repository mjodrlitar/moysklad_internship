package ru.moysklad.moySkladApi.product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.strategy.ProductStrategyDispatcher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductClient productClient;
    @Mock
    private ProductStrategyDispatcher strategyDispatcher;

    @InjectMocks
    private ProductService productService;

    @Test
    void getAllMapsRepositoryProductsToResponses() {
        GoodEntity good = new GoodEntity();
        ServiceEntity service = new ServiceEntity();
        BundleEntity bundle = new BundleEntity();
        ProductResponse response = serviceResponse(UUID.randomUUID(), "Delivery");
        when(strategyDispatcher.findAll()).thenReturn(List.of(good, service, bundle));
        when(strategyDispatcher.toResponse(good)).thenReturn(response);
        when(strategyDispatcher.toResponse(service)).thenReturn(response);
        when(strategyDispatcher.toResponse(bundle)).thenReturn(response);

        List<ProductResponse> result = productService.getAll();

        assertEquals(List.of(response, response, response), result);
        verify(strategyDispatcher).toResponse(good);
        verify(strategyDispatcher).toResponse(service);
        verify(strategyDispatcher).toResponse(bundle);
        verifyNoInteractions(productClient);
    }

    @Test
    void getByIdReturnsMappedProduct() {
        UUID id = UUID.randomUUID();
        ServiceEntity service = serviceEntity(id, null);
        ProductResponse response = serviceResponse(id, "Delivery");
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(service));
        when(strategyDispatcher.toResponse(service)).thenReturn(response);

        ProductResponse result = productService.getById(id);

        assertSame(response, result);
        verify(strategyDispatcher).toResponse(service);
    }

    @Test
    void getByIdThrowsNotFoundWhenProductDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(strategyDispatcher.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.getById(id)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(productClient);
        verify(strategyDispatcher).findById(id);
    }

    @Test
    void createPersistsProductSynchronizesItAndReturnsResponse() {
        UUID moySkladId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ServiceEntity entity = new ServiceEntity();
        MoySkladApiProductRequest.ServiceRequest upstreamRequest =
            new MoySkladApiProductRequest.ServiceRequest("Delivery", null, "Delivery service", BigDecimal.TEN);
        MoySkladApiProductResponse.ServiceResponse upstreamResponse =
            upstreamResponse(moySkladId, accountId);
        ProductResponse response = serviceResponse(UUID.randomUUID(), "Delivery");
        when(strategyDispatcher.toEntity(request)).thenReturn(entity);
        when(strategyDispatcher.save(entity)).thenReturn(entity);
        when(strategyDispatcher.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.create(upstreamRequest)).thenReturn(upstreamResponse);
        when(strategyDispatcher.toResponse(entity)).thenReturn(response);

        ProductResponse result = productService.create(request);

        assertSame(response, result);
        assertEquals(moySkladId, entity.getMoySkladId());
        assertEquals(accountId, entity.getAccountId());
        verify(strategyDispatcher, times(2)).save(entity);
        verify(productClient).create(upstreamRequest);
        verify(strategyDispatcher).toResponse(entity);
    }

    @Test
    void createThrowsWhenMoySkladReturnsNoProductId() {
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ServiceEntity entity = new ServiceEntity();
        MoySkladApiProductRequest.ServiceRequest upstreamRequest =
            new MoySkladApiProductRequest.ServiceRequest("Delivery", null, "Delivery service", BigDecimal.TEN);
        when(strategyDispatcher.toEntity(request)).thenReturn(entity);
        when(strategyDispatcher.save(entity)).thenReturn(entity);
        when(strategyDispatcher.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.create(upstreamRequest)).thenReturn(null);

        assertThrows(IllegalStateException.class, () -> productService.create(request));

        verify(strategyDispatcher).save(entity);
        verify(productClient).create(upstreamRequest);
        verify(strategyDispatcher, never()).delete(entity);
        verify(strategyDispatcher).toEntity(request);
        verify(strategyDispatcher).toMoySkladRequest(entity);
    }

    @Test
    void updateUpdatesLocalAndUpstreamProducts() {
        UUID id = UUID.randomUUID();
        UUID moySkladId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, moySkladId);
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Updated description", BigDecimal.TEN);
        MoySkladApiProductRequest.ServiceRequest upstreamRequest =
            new MoySkladApiProductRequest.ServiceRequest("Delivery", null, "Updated description", BigDecimal.TEN);
        MoySkladApiProductResponse.ServiceResponse upstreamResponse =
            upstreamResponse(moySkladId, accountId);
        ProductResponse response = serviceResponse(id, "Delivery");
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(entity));
        when(strategyDispatcher.updateEntity(entity, request)).thenReturn(entity);
        when(strategyDispatcher.save(entity)).thenReturn(entity);
        when(strategyDispatcher.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.update(entity.getType(), moySkladId, upstreamRequest)).thenReturn(upstreamResponse);
        when(strategyDispatcher.toResponse(entity)).thenReturn(response);

        ProductResponse result = productService.update(id, request);

        assertSame(response, result);
        assertEquals(accountId, entity.getAccountId());
        verify(strategyDispatcher).updateEntity(entity, request);
        verify(productClient).update(entity.getType(), moySkladId, upstreamRequest);
        verify(strategyDispatcher, times(2)).save(entity);
    }

    @Test
    void updateRejectsChangingProductType() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, UUID.randomUUID());
        ProductRequest.GoodRequest request =
            new ProductRequest.GoodRequest("Item", null, BigDecimal.TEN, 1.0, 1.0, null);
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(entity));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.update(id, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(strategyDispatcher, never()).save(entity);
        verifyNoInteractions(productClient);
        verify(strategyDispatcher).findById(id);
    }

    @Test
    void updateRejectsProductNotYetSynchronized() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, null);
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Updated description", BigDecimal.TEN);
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(entity));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.update(id, request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(strategyDispatcher, never()).save(entity);
        verifyNoInteractions(productClient);
        verify(strategyDispatcher).findById(id);
    }

    @Test
    void deleteRemovesProductFromMoySkladAndRepository() {
        UUID id = UUID.randomUUID();
        UUID moySkladId = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, moySkladId);
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(entity));

        productService.delete(id);

        verify(productClient).delete(entity.getType(), moySkladId);
        verify(strategyDispatcher).delete(entity);
    }

    @Test
    void deleteRemovesUnsynchronizedProductWithoutCallingMoySklad() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, null);
        when(strategyDispatcher.findById(id)).thenReturn(Optional.of(entity));

        productService.delete(id);

        verify(productClient, never()).delete(entity.getType(), null);
        verify(strategyDispatcher).delete(entity);
    }

    @Test
    void deleteThrowsNotFoundWhenProductDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(strategyDispatcher.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.delete(id)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(productClient);
    }

    private static ServiceEntity serviceEntity(UUID id, UUID moySkladId) {
        ServiceEntity entity = new ServiceEntity();
        entity.setId(id);
        entity.setMoySkladId(moySkladId);
        return entity;
    }

    private static ProductResponse.ServiceResponse serviceResponse(UUID id, String name) {
        return new ProductResponse.ServiceResponse(id, name, "Description", BigDecimal.TEN);
    }

    private static MoySkladApiProductResponse.ServiceResponse upstreamResponse(UUID id, UUID accountId) {
        return new MoySkladApiProductResponse.ServiceResponse(
            id, accountId, "Delivery", null, "Description", null, BigDecimal.TEN,
            false, false, null, false, 0, false
        );
    }
}
