package ru.moysklad.moyskladapi.product.persistence.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;

import java.util.Optional;
import java.util.UUID;

//polymorphic access to any product (good, service or bundle) by id - for the sync, which knows only the id
public interface CommonProductRepository extends ProductRepository<ProductEntity> {
    //lock the products row before loading the entity - joined inheritance adds outer joins,
    //which can make hibernate load the state first and acquire the lock in a separate query
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p.id from ProductEntity p where p.id = :id")
    Optional<UUID> lockById(@Param("id") UUID id);

    //must run inside the caller's transaction, so the lock stays held while the product is used
    default Optional<ProductEntity> findForUpdate(UUID id) {
        return lockById(id).flatMap(this::findById);
    }
}
