package ru.moysklad.moySkladApi.product.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

// A common abstract class from which other 3 classes will be inherited
@Getter
@Setter
@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "product_type")
@Table(name = "products")
public abstract class ProductEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    protected UUID id;

    protected UUID accountId;

    //the id extracted from returned by Moy Sklad response when PUTing or POSTing data to it
    protected UUID moySkladId;

    protected Boolean archived = false;

    @Column(nullable = false)
    protected String name;

    protected String code;
    protected String description;
    protected Boolean discountProhibited = false;
    protected  int effectiveVat;
    protected Boolean effectiveVatEnabled;
    protected Integer vat;

    @Column(name = "vat_enabled")
    protected Boolean vatEnabled = false;

    protected BigDecimal price;
    protected LocalDateTime created = LocalDateTime.now();
    public abstract ProductType getType();
}
