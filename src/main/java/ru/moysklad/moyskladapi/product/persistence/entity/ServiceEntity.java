package ru.moysklad.moyskladapi.product.persistence.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@DiscriminatorValue("SERVICE")
@Table(name = "services")
public class ServiceEntity extends ProductEntity{
    public ProductType getType() { return ProductType.SERVICE; }
    //according to its docs - https://dev.moysklad.ru/doc/api/remap/1.2/#/dictionaries/service#2-usluga service
    //doesn't have any specific fields that distinguish it from ProductEntity. Keep it anyway to implement strategy
    //pattern and based in types discrimination
}
