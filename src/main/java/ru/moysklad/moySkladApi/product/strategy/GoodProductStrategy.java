package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.stereotype.Component;
import ru.moysklad.moySkladApi.product.dto.AlcoholicProductData;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class GoodProductStrategy implements ProductStrategy<ProductRequest.GoodRequest, GoodEntity> {
    private final GoodRepository repository;

    public GoodProductStrategy(GoodRepository repository) {
        this.repository = repository;
    }

    @Override
    public ProductType type() {
        return ProductType.PRODUCT;
    }

    @Override
    public List<GoodEntity> findAll() {
        return repository.findAll();
    }

    @Override
    public Optional<GoodEntity> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public GoodEntity save(GoodEntity entity) {
        return repository.save(entity);
    }

    @Override
    public void delete(GoodEntity entity) {
        repository.delete(entity);
    }

    @Override
    public GoodEntity toEntity(ProductRequest.GoodRequest request) {
        requireRequestType(request);
        GoodEntity entity = new GoodEntity();
        applyRequest(entity, request);
        return entity;
    }

    @Override
    public GoodEntity updateEntity(GoodEntity entity, ProductRequest.GoodRequest request) {
        requireRequestType(request);
        if (entity.getType() != type()) {
            throw new IllegalArgumentException("Product entity type must match " + type());
        }
        applyRequest(entity, request);
        return entity;
    }

    private void applyRequest(GoodEntity entity, ProductRequest.GoodRequest request) {
        entity.setName(request.getName());
        entity.setDescription(request.getDescription());
        entity.setPrice(request.getPrice());
        applySpecificFields(entity, request);
    }

    private void applySpecificFields(GoodEntity entity, ProductRequest.GoodRequest request) {
        entity.setWeight(request.getWeight());
        entity.setVolume(request.getVolume());
        entity.setAlcoholic(toEntityAlcoholicData(request.getAlcoholic()));
    }

    private void requireRequestType(ProductRequest.GoodRequest request) {
        if (request == null || request.getType() != type()) {
            throw new IllegalArgumentException("Product request type must match " + type());
        }
    }

    @Override
    public MoySkladApiProductRequest toMoySkladRequest(GoodEntity good) {
        return new MoySkladApiProductRequest.GoodRequest(
            good.getName(),
            good.getCode(),
            good.getDescription(),
            good.getPrice(),
            good.getWeight(),
            good.getVolume(),
            toMoySkladAlcoholicData(good.getAlcoholic())
        );
    }

    @Override
    public ProductResponse toResponse(GoodEntity good) {
        return new ProductResponse.GoodResponse(
            good.getId(),
            good.getName(),
            good.getDescription(),
            good.getPrice(),
            good.getWeight(),
            good.getVolume(),
            toApiAlcoholicData(good.getAlcoholic())
        );
    }

    private GoodEntity.AlcoholicProductData toEntityAlcoholicData(
        AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        GoodEntity.AlcoholicProductData entityData = new GoodEntity.AlcoholicProductData();
        entityData.setExcise(data.excise());
        entityData.setType(data.type());
        entityData.setStrength(data.strength());
        entityData.setVolume(data.volume());
        return entityData;
    }

    private MoySkladApiProductRequest.AlcoholicData toMoySkladAlcoholicData(
        GoodEntity.AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        return new MoySkladApiProductRequest.AlcoholicData(
            data.getExcise(),
            data.getType(),
            data.getStrength(),
            data.getVolume()
        );
    }

    private AlcoholicProductData toApiAlcoholicData(
        GoodEntity.AlcoholicProductData data
    ) {
        if (data == null) {
            return null;
        }
        return new AlcoholicProductData(
            data.getExcise(),
            data.getType(),
            data.getStrength(),
            data.getVolume()
        );
    }

}
