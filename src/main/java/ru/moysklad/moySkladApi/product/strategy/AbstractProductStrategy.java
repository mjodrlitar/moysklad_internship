package ru.moysklad.moySkladApi.product.strategy;

import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;

// contains a common set of additional helpers. we could perform things without it,
// but there would be a lot of code duplication in each ProductStrategy implementors, so we just keep it here
abstract class AbstractProductStrategy implements ProductStrategy {
    protected void copyRequestFields(ProductEntity entity, ProductRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
    }

    protected void preserveLocalFields(ProductEntity updated, ProductEntity existing) {
        updated.setId(existing.getId());
        updated.setAccountId(existing.getAccountId());
        updated.setMoySkladId(existing.getMoySkladId());
        updated.setArchived(existing.getArchived());
        updated.setCreated(existing.getCreated());
    }

    protected void requireMatchingType(ProductEntity entity, ProductRequest request) {
        if (entity.getType() != type() || request.getType() != type()) {
            throw new IllegalArgumentException("Product entity and request types must match " + type());
        }
    }
}
