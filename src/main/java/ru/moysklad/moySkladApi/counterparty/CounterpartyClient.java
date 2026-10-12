package ru.moysklad.moySkladApi.counterparty;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.moysklad.moySkladApi.organization.MoySkladListResponse;

import java.util.List;
import java.util.UUID;

@Component
public class CounterpartyClient {
    private final RestClient restClient;

    public CounterpartyClient(RestClient moySkladRestClient) {
        this.restClient = moySkladRestClient;
    }

    public List<MoySkladApiCounterpartyDto> getAll() {
        MoySkladListResponse<MoySkladApiCounterpartyDto> response = restClient.get()
                .uri("/entity/counterparty")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return response != null && response.rows() != null ? response.rows() : List.of();
    }

    public MoySkladApiCounterpartyDto getById(UUID id) {
        return restClient.get()
                .uri("/entity/counterparty/{id}", id)
                .retrieve()
                .body(MoySkladApiCounterpartyDto.class);
    }

    public MoySkladApiCounterpartyDto create(MoySkladApiCounterpartyRequest request) {
        return restClient.post()
                .uri("/entity/counterparty")
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterpartyDto.class);
    }

    public MoySkladApiCounterpartyDto update(UUID id, MoySkladApiCounterpartyRequest request) {
        return restClient.put()
                .uri("/entity/counterparty/{id}", id)
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterpartyDto.class);
    }

    public void delete(UUID id) {
        restClient.delete()
                .uri("/entity/counterparty/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }
}
