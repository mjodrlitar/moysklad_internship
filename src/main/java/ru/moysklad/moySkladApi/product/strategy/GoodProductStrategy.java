package ru.moysklad.moySkladApi.product.strategy;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.moysklad.moySkladApi.product.ProductClient;
import ru.moysklad.moySkladApi.product.dto.AlcoholicProductData;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductRequest;
import ru.moysklad.moySkladApi.product.dto.MoySkladApiProductResponse;
import ru.moysklad.moySkladApi.product.dto.ProductRequest;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.GoodEntity;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import ru.moysklad.moySkladApi.product.repo.GoodRepository;

@Component
public class GoodProductStrategy implements ProductStrategy {
    private final GoodRepository repository;
    private final ProductClient productClient;

    public GoodProductStrategy(GoodRepository repository, ProductClient productClient) {
        this.repository = repository;
        this.productClient = productClient;
    }

    @Override
    public ProductType type() {
        return ProductType.PRODUCT;
    }

    @Override
    public ProductResponse handle(ProductRequest request) {
        if (!(request instanceof ProductRequest.GoodRequest goodRequest) || request.getType() != type()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request type does not match product subtype");
        }
        GoodEntity saved = repository.save(toEntity(goodRequest));
        MoySkladApiProductResponse upstream = productClient.create(toMoySkladRequest(saved));
        applyMoySkladIdentity(saved, upstream);
        return toResponse(repository.save(saved));
    }

    private GoodEntity toEntity(ProductRequest.GoodRequest request) {
        requireRequestType(request);
        GoodEntity entity = new GoodEntity();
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

    private MoySkladApiProductRequest toMoySkladRequest(GoodEntity good) {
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

    private ProductResponse toResponse(GoodEntity good) {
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

    private void applyMoySkladIdentity(GoodEntity entity, MoySkladApiProductResponse response) {
        if (response == null || response.getId() == null) {
            throw new IllegalStateException("MoySklad returned an empty product response or omitted its id");
        }
        entity.setMoySkladId(response.getId());
        if (response.getAccountId() != null) {
            entity.setAccountId(response.getAccountId());
        }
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
