package ru.moysklad.moySkladApi.product.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;

import java.util.List;
import java.util.UUID;

// as for now - one single repo. If it will be necessary - will add other 3 specific repos

public interface ProductRepository extends JpaRepository<ProductEntity, UUID> {
    List<ProductEntity> findByName(String name);
}
