package ru.moysklad.moySkladApi.counterparty;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.moysklad.moySkladApi.organization.MoySkladListResponse;

import java.util.List;
import java.util.UUID;

@Component
public class CounterpartyClient {
    private final RestClient restClient;

    public CounterpartyClient(RestClient.Builder builder,
                              @Value("${moysklad.token}") String bearerToken) {
        this.restClient = builder
                .baseUrl("https://api.moysklad.ru/api/remap/1.2")
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().setBearerAuth(bearerToken);
                    return execution.execute(request, body);
                })
                .build();
    }

    public List<MoySkladApiCounterPartyDto> getAll() {
        MoySkladListResponse<MoySkladApiCounterPartyDto> response = restClient.get()
                .uri("/entity/counterparty")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return response != null && response.rows() != null ? response.rows() : List.of();
    }

    public MoySkladApiCounterPartyDto getById(UUID id) {
        return restClient.get()
                .uri("/entity/counterparty/{id}", id)
                .retrieve()
                .body(MoySkladApiCounterPartyDto.class);
    }

    public MoySkladApiCounterPartyDto create(MoySkladApiCounterPartyRequest request) {
        return restClient.post()
                .uri("/entity/counterparty")
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterPartyDto.class);
    }

    public MoySkladApiCounterPartyDto update(UUID id, MoySkladApiCounterPartyRequest request) {
        return restClient.put()
                .uri("/entity/counterparty/{id}", id)
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterPartyDto.class);
    }

    public void delete(UUID id) {
        restClient.delete()
                .uri("/entity/counterparty/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }
}
