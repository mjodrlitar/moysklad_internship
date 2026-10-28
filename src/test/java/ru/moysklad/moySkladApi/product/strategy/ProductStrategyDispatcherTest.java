package ru.moysklad.moySkladApi.product.strategy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.entity.ServiceEntity;
import ru.moysklad.moySkladApi.product.repo.BundleRepository;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;
import ru.moysklad.moySkladApi.product.repo.ServiceRepository;

import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ProductStrategyDispatcherTest {
    private ProductStrategyDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new ProductStrategyDispatcher(
            new GoodProductStrategy(mock(GoodRepository.class)),
            new ServiceProductStrategy(mock(ServiceRepository.class)),
            new BundleProductStrategy(
                mock(BundleRepository.class),
                mock(GoodRepository.class),
                mock(ServiceRepository.class),
                "http://localhost"
            )
        );
    }

    @Test
    void selectsStrategyToCreateEntityAndMapResponse() {
        ProductRequest.ServiceRequest request =
            new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);

        ServiceEntity entity = assertInstanceOf(ServiceEntity.class, dispatcher.toEntity(request));
        ProductResponse.ServiceResponse response =
            assertInstanceOf(ProductResponse.ServiceResponse.class, dispatcher.toResponse(entity));

        assertEquals("Delivery", response.getName());
    }

    @Test
    void rejectsRequestWhoseDeclaredTypeDoesNotMatchItsSubtype() {
        ProductRequest.GoodRequest request =
            new ProductRequest.GoodRequest("Item", null, BigDecimal.TEN, 1.0, 1.0, null);
        request.setType(ProductType.SERVICE);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> dispatcher.toEntity(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsRequestWithoutDeclaredType() {
        ProductRequest.GoodRequest request =
            new ProductRequest.GoodRequest("Item", null, BigDecimal.TEN, 1.0, 1.0, null);
        request.setType(null);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> dispatcher.toEntity(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsUpdateRequestWithDifferentSubtype() {
        ServiceEntity entity = new ServiceEntity();
        ProductRequest.GoodRequest request =
            new ProductRequest.GoodRequest("Item", null, BigDecimal.TEN, 1.0, 1.0, null);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> dispatcher.updateEntity(entity, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void mapsEntityToMoySkladRequestUsingSelectedStrategy() {
        ServiceEntity entity = new ServiceEntity();
        entity.setName("Delivery");
        entity.setDescription("Delivery service");
        entity.setPrice(BigDecimal.TEN);

        MoySkladApiProductRequest.ServiceRequest request =
            assertInstanceOf(MoySkladApiProductRequest.ServiceRequest.class,
                dispatcher.toMoySkladRequest(entity));

        assertEquals("Delivery", request.getName());
    }
}
