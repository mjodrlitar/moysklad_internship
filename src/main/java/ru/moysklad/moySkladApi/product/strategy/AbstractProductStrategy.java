package ru.moysklad.moySkladApi.product.strategy;

import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;
import ru.moysklad.moySkladApi.product.repo.ProductRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

// contains a common set of additional helpers. we could perform things without it,
// but there would be a lot of code duplication in each ProductStrategy implementors, so we just keep it here
abstract class AbstractProductStrategy<R extends ProductRequest, E extends ProductEntity>
    implements ProductStrategy<R, E> {
    private final ProductRepository<E> repository;

    protected AbstractProductStrategy(ProductRepository<E> repository) {
        this.repository = repository;
    }

    @Override
    public final List<E> findAll() {
        return repository.findAll();
    }

    @Override
    public final Optional<E> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public final E save(E entity) {
        return repository.save(entity);
    }

    @Override
    public final void delete(E entity) {
        repository.delete(entity);
    }

    @Override
    public final E toEntity(R request) {
        requireRequestType(request);
        E entity = newEntity();
        applyRequest(entity, request);
        return entity;
    }

    @Override
    public final E updateEntity(E entity, R request) {
        requireRequestType(request);
        if (entity.getType() != type()) {
            throw new IllegalArgumentException("Product entity type must match " + type());
        }
        applyRequest(entity, request);
        return entity;
    }

    private void applyRequest(E entity, R request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        applySpecificFields(entity, request);
    }

    protected abstract E newEntity();

    protected abstract void applySpecificFields(E entity, R request);

    private void requireRequestType(R request) {
        if (request == null || request.getType() != type()) {
            throw new IllegalArgumentException("Product request type must match " + type());
        }
    }
}
