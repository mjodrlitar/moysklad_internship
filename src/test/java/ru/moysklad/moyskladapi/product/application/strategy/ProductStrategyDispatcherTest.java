package ru.moysklad.moyskladapi.product.application.strategy;

import org.junit.jupiter.api.Test;
import ru.moysklad.moyskladapi.product.api.dto.ProductRequest;
import ru.moysklad.moyskladapi.product.api.dto.ProductResponse;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductType;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductStrategyDispatcherTest {
    @Test
    void dispatchesRequestToStrategyRegisteredForItsType() {
        ProductStrategy strategy = mock(ProductStrategy.class);
        ProductStrategy otherStrategy = mock(ProductStrategy.class);
        ProductStrategy bundleStrategy = mock(ProductStrategy.class);
        when(strategy.type()).thenReturn(ProductType.SERVICE);
        when(otherStrategy.type()).thenReturn(ProductType.PRODUCT);
        when(bundleStrategy.type()).thenReturn(ProductType.BUNDLE);
        ProductStrategyDispatcher dispatcher =
                new ProductStrategyDispatcher(List.of(strategy, otherStrategy, bundleStrategy));
        ProductRequest.ServiceRequest request =
                new ProductRequest.ServiceRequest("Delivery", "Delivery service", BigDecimal.TEN);
        ProductResponse response =
                new ProductResponse.ServiceResponse(null, "Delivery", "Delivery service", BigDecimal.TEN);
        when(strategy.create(request)).thenReturn(response);

        assertSame(response, dispatcher.apply(request));

        verify(strategy).create(request);
    }

    @Test
    void rejectsConfigurationWithoutStrategyForEveryProductType() {
        ProductStrategy strategy = mock(ProductStrategy.class);
        when(strategy.type()).thenReturn(ProductType.SERVICE);

        assertThrows(
                IllegalStateException.class,
                () -> new ProductStrategyDispatcher(List.of(strategy))
        );
    }
}
