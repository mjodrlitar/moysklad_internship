package ru.moysklad.moySkladApi.product.strategy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.moysklad.moySkladApi.product.ProductClient;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.BundleEntity;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.BundleRepository;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductStrategyCreationTest {
    @Mock
    private GoodRepository goodRepository;
    @Mock
    private ServiceRepository serviceRepository;
    @Mock
    private BundleRepository bundleRepository;
    @Mock
    private ProductClient productClient;

    @Test
    void createsAndSynchronizesGood() {
        when(goodRepository.save(any(GoodEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productClient.create(any())).thenReturn(goodResponse(UUID.randomUUID(), UUID.randomUUID()));
        GoodProductStrategy strategy = new GoodProductStrategy(goodRepository, productClient);
        ProductRequest.GoodRequest request =
                new ProductRequest.GoodRequest("Item", "Description", BigDecimal.TEN, 1.0, 2.0, null);

        ProductResponse.GoodResponse response =
                assertInstanceOf(ProductResponse.GoodResponse.class, strategy.handle(request));

        assertEquals("Item", response.getName());
        ArgumentCaptor<MoySkladApiProductRequest> requestCaptor =
                ArgumentCaptor.forClass(MoySkladApiProductRequest.class);
        verify(productClient).create(requestCaptor.capture());
        assertInstanceOf(MoySkladApiProductRequest.GoodRequest.class, requestCaptor.getValue());
        verify(goodRepository, times(2)).save(any(GoodEntity.class));
    }

    @Test
    void createsAndSynchronizesService() {
        when(serviceRepository.save(any(ServiceEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productClient.create(any())).thenReturn(serviceResponse(UUID.randomUUID(), UUID.randomUUID()));
        ServiceProductStrategy strategy = new ServiceProductStrategy(serviceRepository, productClient);
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);

        ProductResponse.ServiceResponse response =
                assertInstanceOf(ProductResponse.ServiceResponse.class, strategy.handle(request));

        assertEquals("Delivery", response.getName());
        ArgumentCaptor<MoySkladApiProductRequest> requestCaptor =
                ArgumentCaptor.forClass(MoySkladApiProductRequest.class);
        verify(productClient).create(requestCaptor.capture());
        assertInstanceOf(MoySkladApiProductRequest.ServiceRequest.class, requestCaptor.getValue());
        verify(serviceRepository, times(2)).save(any(ServiceEntity.class));
    }

    @Test
    void createsAndSynchronizesBundleWithProductComponent() {
        UUID componentId = UUID.randomUUID();
        UUID componentMoySkladId = UUID.randomUUID();
        GoodEntity component = new GoodEntity();
        component.setId(componentId);
        component.setMoySkladId(componentMoySkladId);
        component.setAccountId(UUID.randomUUID());
        when(goodRepository.findById(componentId)).thenReturn(Optional.of(component));
        when(bundleRepository.save(any(BundleEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(productClient.create(any())).thenReturn(bundleResponse(UUID.randomUUID(), UUID.randomUUID()));
        BundleProductStrategy strategy = new BundleProductStrategy(
                bundleRepository,
                goodRepository,
                serviceRepository,
                productClient,
                "http://localhost/"
        );
        ProductRequest.BundleRequest request = new ProductRequest.BundleRequest(
                "Kit",
                "Bundle description",
                BigDecimal.TEN,
                List.of(new ProductRequest.BundleComponentRequest(componentId, BigDecimal.ONE))
        );

        ProductResponse.BundleResponse response =
                assertInstanceOf(ProductResponse.BundleResponse.class, strategy.handle(request));

        assertEquals("Kit", response.getName());
        ArgumentCaptor<MoySkladApiProductRequest> requestCaptor =
                ArgumentCaptor.forClass(MoySkladApiProductRequest.class);
        verify(productClient).create(requestCaptor.capture());
        MoySkladApiProductRequest.BundleRequest upstreamRequest =
                assertInstanceOf(MoySkladApiProductRequest.BundleRequest.class, requestCaptor.getValue());
        assertEquals(1, upstreamRequest.getComponents().size());
        assertEquals(
                "http://localhost/entity/product/" + componentMoySkladId,
                upstreamRequest.getComponents().getFirst().assortment().meta().href()
        );
        verify(bundleRepository, times(2)).save(any(BundleEntity.class));
    }

    @Test
    void rejectsEmptyMoySkladResponseAfterInitialSave() {
        when(serviceRepository.save(any(ServiceEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ServiceProductStrategy strategy = new ServiceProductStrategy(serviceRepository, productClient);
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);

        assertThrows(IllegalStateException.class, () -> strategy.handle(request));

        verify(serviceRepository).save(any(ServiceEntity.class));
        verify(productClient).create(any());
    }

    private static MoySkladApiProductResponse.GoodResponse goodResponse(UUID id, UUID accountId) {
        MoySkladApiProductResponse.GoodResponse response = new MoySkladApiProductResponse.GoodResponse();
        response.setId(id);
        response.setAccountId(accountId);
        return response;
    }

    private static MoySkladApiProductResponse.ServiceResponse serviceResponse(UUID id, UUID accountId) {
        MoySkladApiProductResponse.ServiceResponse response = new MoySkladApiProductResponse.ServiceResponse();
        response.setId(id);
        response.setAccountId(accountId);
        return response;
    }

    private static MoySkladApiProductResponse.BundleResponse bundleResponse(UUID id, UUID accountId) {
        MoySkladApiProductResponse.BundleResponse response = new MoySkladApiProductResponse.BundleResponse();
        response.setId(id);
        response.setAccountId(accountId);
        return response;
    }
}
