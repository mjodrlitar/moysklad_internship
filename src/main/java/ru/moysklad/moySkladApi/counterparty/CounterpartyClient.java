package ru.moysklad.moySkladApi.counterparty;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import ru.moysklad.moySkladApi.counterparty.dto.MoySkladApiCounterpartyResponse;
import ru.moysklad.moySkladApi.counterparty.dto.MoySkladApiCounterpartyRequest;
import ru.moysklad.moySkladApi.organization.dto.MoySkladListResponse;

import java.util.List;
import java.util.UUID;

@Component
public class CounterpartyClient {
    private final RestClient moySkladClient;
    String entityPath = "/entity/counterparty";

    public CounterpartyClient(RestClient r) {
        this.moySkladClient = r;
    }

    public List<MoySkladApiCounterpartyResponse> getAll() {
        MoySkladListResponse<MoySkladApiCounterpartyResponse> response = moySkladClient.get()
                .uri(entityPath)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return response != null && response.rows() != null ? response.rows() : List.of();
    }

    public MoySkladApiCounterpartyResponse getById(UUID id) {
        return moySkladClient.get()
                .uri(entityPath + "/{id}", id)
                .retrieve()
                .body(MoySkladApiCounterpartyResponse.class);
    }

    public MoySkladApiCounterpartyResponse create(MoySkladApiCounterpartyRequest request) {
        return moySkladClient.post()
                .uri(entityPath)
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterpartyResponse.class);
    }

    public MoySkladApiCounterpartyResponse update(UUID id, MoySkladApiCounterpartyRequest request) {
        return moySkladClient.put()
                .uri(entityPath + "/{id}", id)
                .body(request)
                .retrieve()
                .body(MoySkladApiCounterpartyResponse.class);
    }

    public void delete(UUID id) {
        moySkladClient.delete()
                .uri(entityPath + "/{id}", id)
                .retrieve()
                .toBodilessEntity();
    }
}
