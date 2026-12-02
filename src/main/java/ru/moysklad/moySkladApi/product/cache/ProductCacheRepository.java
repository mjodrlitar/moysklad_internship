package ru.moysklad.moySkladApi.product.cache;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import ru.moysklad.moySkladApi.product.dto.ProductResponse;
import ru.moysklad.moySkladApi.product.entity.ProductType;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

//JSON snapshots of goods and services, addressed by the local products.id.
//Redis/JSON errors propagate: the caller decides whether to fall back to the DB or retry an event.
//StringRedisTemplate already translates Redis exceptions; JPA exception translation is not needed here.
@Component
public class ProductCacheRepository {
    private static final String KEY_PREFIX = "products:v1:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration ttl;

    public ProductCacheRepository(
        StringRedisTemplate redisTemplate,
        ObjectMapper objectMapper,
        @Value("${app.product-cache.ttl}") Duration ttl
    ) {
        Assert.isTrue(ttl != null && ttl.toMillis() > 0, "Product cache TTL must be at least 1ms");
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.ttl = ttl;
    }

    public void save(ProductResponse product) {
        validate(product);
        //one SET with expiration: a failure cannot leave a new key without a TTL
        redisTemplate.opsForValue().set(key(product.getId()), objectMapper.writeValueAsString(product), ttl);
    }

    public Optional<ProductResponse> findById(UUID id) {
        String json = redisTemplate.opsForValue().get(key(id));
        if (json == null) {
            return Optional.empty();
        }
        ProductResponse product = objectMapper.readValue(json, ProductResponse.class);
        validate(product);
        if (!id.equals(product.getId())) {
            throw new IllegalStateException("Cached product id does not match its Redis key");
        }
        return Optional.of(product);
    }

    public void deleteById(UUID id) {
        redisTemplate.delete(key(id));
    }

    private static String key(UUID id) {
        Assert.notNull(id, "Product id must not be null");
        return KEY_PREFIX + id;
    }

    private static void validate(ProductResponse product) {
        Assert.notNull(product, "Cached product must not be null");
        Assert.notNull(product.getId(), "Product id must not be null");
        boolean supported = product instanceof ProductResponse.GoodResponse && product.getType() == ProductType.PRODUCT
            || product instanceof ProductResponse.ServiceResponse && product.getType() == ProductType.SERVICE;
        Assert.isTrue(supported, "Product cache supports only matching PRODUCT and SERVICE response types");
    }
}
