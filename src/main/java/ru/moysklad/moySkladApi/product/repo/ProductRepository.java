package ru.moysklad.moySkladApi.product.repo;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.moysklad.moySkladApi.product.entity.ProductEntity;

import java.util.List;
import java.util.UUID;

@NoRepositoryBean
public interface ProductRepository<E extends ProductEntity> extends JpaRepository<E, UUID> {
    List<E> findByName(String name);
}
