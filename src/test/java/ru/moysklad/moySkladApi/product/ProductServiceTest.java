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
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.ProductRepository;
import ru.moysklad.moySkladApi.product.strategy.BundleProductStrategy;
import ru.moysklad.moySkladApi.product.strategy.GoodProductStrategy;
import ru.moysklad.moySkladApi.product.strategy.ServiceProductStrategy;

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
    private ProductRepository productRepository;
    @Mock
    private ProductClient productClient;
    @Mock
    private GoodProductStrategy goodProductStrategy;
    @Mock
    private ServiceProductStrategy serviceProductStrategy;
    @Mock
    private BundleProductStrategy bundleProductStrategy;

    @InjectMocks
    private ProductService productService;

    @Test
    void getAllMapsRepositoryProductsToResponses() {
        ServiceEntity service = new ServiceEntity();
        ProductResponse response = serviceResponse(UUID.randomUUID(), "Delivery");
        when(productRepository.findAll()).thenReturn(List.of(service));
        when(serviceProductStrategy.toResponse(service)).thenReturn(response);

        List<ProductResponse> result = productService.getAll();

        assertEquals(List.of(response), result);
        verify(serviceProductStrategy).toResponse(service);
        verifyNoInteractions(productClient);
    }

    @Test
    void getByIdReturnsMappedProduct() {
        UUID id = UUID.randomUUID();
        ServiceEntity service = serviceEntity(id, null);
        ProductResponse response = serviceResponse(id, "Delivery");
        when(productRepository.findById(id)).thenReturn(Optional.of(service));
        when(serviceProductStrategy.toResponse(service)).thenReturn(response);

        ProductResponse result = productService.getById(id);

        assertSame(response, result);
        verify(serviceProductStrategy).toResponse(service);
    }

    @Test
    void getByIdThrowsNotFoundWhenProductDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.getById(id)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(productClient, goodProductStrategy, serviceProductStrategy, bundleProductStrategy);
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
        when(serviceProductStrategy.toEntity(request)).thenReturn(entity);
        when(productRepository.save(entity)).thenReturn(entity);
        when(serviceProductStrategy.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.create(upstreamRequest)).thenReturn(upstreamResponse);
        when(serviceProductStrategy.toResponse(entity)).thenReturn(response);

        ProductResponse result = productService.create(request);

        assertSame(response, result);
        assertEquals(moySkladId, entity.getMoySkladId());
        assertEquals(accountId, entity.getAccountId());
        verify(productRepository, times(2)).save(entity);
        verify(productClient).create(upstreamRequest);
        verify(serviceProductStrategy).toResponse(entity);
    }

    @Test
    void createThrowsWhenMoySkladReturnsNoProductId() {
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ServiceEntity entity = new ServiceEntity();
        MoySkladApiProductRequest.ServiceRequest upstreamRequest =
            new MoySkladApiProductRequest.ServiceRequest("Delivery", null, "Delivery service", BigDecimal.TEN);
        when(serviceProductStrategy.toEntity(request)).thenReturn(entity);
        when(productRepository.save(entity)).thenReturn(entity);
        when(serviceProductStrategy.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.create(upstreamRequest)).thenReturn(null);

        assertThrows(IllegalStateException.class, () -> productService.create(request));

        verify(productRepository).save(entity);
        verify(productClient).create(upstreamRequest);
        verify(productRepository, never()).delete(entity);
        verifyNoInteractions(goodProductStrategy, bundleProductStrategy);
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
        when(productRepository.findById(id)).thenReturn(Optional.of(entity));
        when(serviceProductStrategy.updateEntity(entity, request)).thenReturn(entity);
        when(productRepository.save(entity)).thenReturn(entity);
        when(serviceProductStrategy.toMoySkladRequest(entity)).thenReturn(upstreamRequest);
        when(productClient.update(entity.getType(), moySkladId, upstreamRequest)).thenReturn(upstreamResponse);
        when(serviceProductStrategy.toResponse(entity)).thenReturn(response);

        ProductResponse result = productService.update(id, request);

        assertSame(response, result);
        assertEquals(accountId, entity.getAccountId());
        verify(serviceProductStrategy).updateEntity(entity, request);
        verify(productClient).update(entity.getType(), moySkladId, upstreamRequest);
        verify(productRepository, times(2)).save(entity);
    }

    @Test
    void updateRejectsChangingProductType() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, UUID.randomUUID());
        ProductRequest.GoodRequest request =
            new ProductRequest.GoodRequest("Item", null, BigDecimal.TEN, 1.0, 1.0, null);
        when(productRepository.findById(id)).thenReturn(Optional.of(entity));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.update(id, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(productRepository, never()).save(entity);
        verifyNoInteractions(productClient, goodProductStrategy, serviceProductStrategy, bundleProductStrategy);
    }

    @Test
    void updateRejectsProductNotYetSynchronized() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, null);
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Updated description", BigDecimal.TEN);
        when(productRepository.findById(id)).thenReturn(Optional.of(entity));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> productService.update(id, request)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(productRepository, never()).save(entity);
        verifyNoInteractions(productClient, goodProductStrategy, serviceProductStrategy, bundleProductStrategy);
    }

    @Test
    void deleteRemovesProductFromMoySkladAndRepository() {
        UUID id = UUID.randomUUID();
        UUID moySkladId = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, moySkladId);
        when(productRepository.findById(id)).thenReturn(Optional.of(entity));

        productService.delete(id);

        verify(productClient).delete(entity.getType(), moySkladId);
        verify(productRepository).delete(entity);
    }

    @Test
    void deleteRemovesUnsynchronizedProductWithoutCallingMoySklad() {
        UUID id = UUID.randomUUID();
        ServiceEntity entity = serviceEntity(id, null);
        when(productRepository.findById(id)).thenReturn(Optional.of(entity));

        productService.delete(id);

        verify(productClient, never()).delete(entity.getType(), null);
        verify(productRepository).delete(entity);
    }

    @Test
    void deleteThrowsNotFoundWhenProductDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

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
