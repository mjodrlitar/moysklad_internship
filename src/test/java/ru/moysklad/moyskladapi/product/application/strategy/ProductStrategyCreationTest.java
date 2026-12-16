package ru.moysklad.moyskladapi.product.application.strategy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.integration.moysklad.dto.MoySkladApiProductRequest;
import ru.moysklad.moyskladapi.product.persistence.entity.BundleComponentEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.BundleEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.GoodEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.ServiceEntity;
import ru.moysklad.moyskladapi.product.persistence.entity.SyncStatus;
import ru.moysklad.moyskladapi.product.persistence.repository.BundleRepository;
import ru.moysklad.moyskladapi.product.persistence.repository.GoodRepository;
import ru.moysklad.moyskladapi.product.persistence.repository.ServiceRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

    @Test
    void createsGoodLocallyAsPendingWithoutMoySkladId() {
        when(goodRepository.save(any(GoodEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        GoodProductStrategy strategy = new GoodProductStrategy(goodRepository);
        ProductRequest.GoodRequest request =
                new ProductRequest.GoodRequest("Item", "Description", BigDecimal.TEN, 1.0, 2.0, null);

        ProductResponse.GoodResponse response =
                assertInstanceOf(ProductResponse.GoodResponse.class, strategy.create(request));

        assertEquals("Item", response.getName());
        assertEquals(SyncStatus.PENDING, response.getSyncStatus());
        ArgumentCaptor<GoodEntity> saved = ArgumentCaptor.forClass(GoodEntity.class);
        verify(goodRepository).save(saved.capture());
        assertNull(saved.getValue().getMoySkladId());
        assertEquals(SyncStatus.PENDING, saved.getValue().getSyncStatus());
    }

    @Test
    void createsServiceLocallyAsPending() {
        when(serviceRepository.save(any(ServiceEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ServiceProductStrategy strategy = new ServiceProductStrategy(serviceRepository);
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);

        ProductResponse.ServiceResponse response =
                assertInstanceOf(ProductResponse.ServiceResponse.class, strategy.create(request));

        assertEquals("Delivery", response.getName());
        assertEquals(SyncStatus.PENDING, response.getSyncStatus());
        verify(serviceRepository).save(any(ServiceEntity.class));
    }

    @Test
    void createsBundleLocallyWithSynchronizedComponent() {
        GoodEntity component = synchronizedGood();
        when(goodRepository.findById(component.getId())).thenReturn(Optional.of(component));
        when(bundleRepository.save(any(BundleEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse.BundleResponse response = assertInstanceOf(
                ProductResponse.BundleResponse.class,
                bundleStrategy().create(bundleRequest(component.getId()))
        );

        assertEquals("Kit", response.getName());
        assertEquals(SyncStatus.PENDING, response.getSyncStatus());
        assertEquals(component.getId(), response.getComponents().getFirst().productId());
    }

    @Test
    void rejectsBundleWithComponentNotYetSynchronized() {
        GoodEntity component = synchronizedGood();
        component.setMoySkladId(null);
        when(goodRepository.findById(component.getId())).thenReturn(Optional.of(component));

        assertThrows(
                ResponseStatusException.class,
                () -> bundleStrategy().create(bundleRequest(component.getId()))
        );
        verify(bundleRepository, never()).save(any());
    }

    @Test
    void mapsGoodToMoySkladRequest() {
        GoodEntity good = new GoodEntity();
        good.setName("Item");
        good.setWeight(1.0);
        good.setVolume(2.0);

        MoySkladApiProductRequest.GoodRequest request = assertInstanceOf(
                MoySkladApiProductRequest.GoodRequest.class,
                new GoodProductStrategy(goodRepository).toMoySkladRequest(good)
        );

        assertEquals("Item", request.getName());
        assertEquals(1.0, request.getWeight());
        assertEquals(2.0, request.getVolume());
    }

    @Test
    void mapsServiceToMoySkladRequest() {
        ServiceEntity service = new ServiceEntity();
        service.setName("Delivery");

        MoySkladApiProductRequest request = new ServiceProductStrategy(serviceRepository).toMoySkladRequest(service);

        assertInstanceOf(MoySkladApiProductRequest.ServiceRequest.class, request);
        assertEquals("Delivery", request.getName());
    }

    @Test
    void mapsBundleComponentsToMoySkladAssortmentReferences() {
        GoodEntity component = synchronizedGood();
        BundleEntity bundle = new BundleEntity();
        bundle.setName("Kit");
        BundleComponentEntity bundleComponent = new BundleComponentEntity();
        bundleComponent.setBundle(bundle);
        bundleComponent.setProduct(component);
        bundleComponent.setQuantity(BigDecimal.ONE);
        bundle.getComponents().add(bundleComponent);

        MoySkladApiProductRequest.BundleRequest request = assertInstanceOf(
                MoySkladApiProductRequest.BundleRequest.class,
                bundleStrategy().toMoySkladRequest(bundle)
        );

        assertEquals(1, request.getComponents().size());
        assertEquals(
                "http://localhost/entity/product/" + component.getMoySkladId(),
                request.getComponents().getFirst().assortment().meta().href()
        );
    }

    private BundleProductStrategy bundleStrategy() {
        return new BundleProductStrategy(bundleRepository, goodRepository, serviceRepository, "http://localhost/");
    }

    private static ProductRequest.BundleRequest bundleRequest(UUID componentId) {
        return new ProductRequest.BundleRequest(
                "Kit",
                "Bundle description",
                BigDecimal.TEN,
                List.of(new ProductRequest.BundleComponentRequest(componentId, BigDecimal.ONE))
        );
    }

    private static GoodEntity synchronizedGood() {
        GoodEntity good = new GoodEntity();
        good.setId(UUID.randomUUID());
        good.setMoySkladId(UUID.randomUUID());
        good.setAccountId(UUID.randomUUID());
        good.setSyncStatus(SyncStatus.SYNCED);
        return good;
    }
}
