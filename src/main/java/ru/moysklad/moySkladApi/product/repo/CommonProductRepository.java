package ru.moysklad.moySkladApi.product.repo;

import ru.moysklad.moySkladApi.product.entity.ProductEntity;

//polymorphic access to any product (good, service or bundle) by id - for the sync, which knows only the id
public interface CommonProductRepository extends ProductRepository<ProductEntity> {
}
