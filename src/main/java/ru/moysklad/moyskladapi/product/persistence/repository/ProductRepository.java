package ru.moysklad.moyskladapi.product.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;
import ru.moysklad.moyskladapi.product.persistence.entity.ProductEntity;

import java.util.List;
import java.util.UUID;

@NoRepositoryBean
public interface ProductRepository<E extends ProductEntity> extends JpaRepository<E, UUID> {
    List<E> findByName(String name);
}
