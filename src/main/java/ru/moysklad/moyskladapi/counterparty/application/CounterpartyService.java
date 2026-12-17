package ru.moysklad.moyskladapi.counterparty.application;

import org.springframework.stereotype.Service;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyRequest;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyResponse;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyUpdateRequest;
import ru.moysklad.moyskladapi.counterparty.integration.moysklad.CounterpartyClient;
import ru.moysklad.moyskladapi.counterparty.integration.moysklad.dto.MoySkladApiCounterpartyRequest;
import ru.moysklad.moyskladapi.counterparty.integration.moysklad.dto.MoySkladApiCounterpartyResponse;

import java.util.List;
import java.util.UUID;

@Service
public class CounterpartyService {
    private final CounterpartyClient counterpartyClient;

    public CounterpartyService(CounterpartyClient counterpartyClient) {
        this.counterpartyClient = counterpartyClient;
    }

    public List<CounterpartyResponse> getAll() {
        return counterpartyClient.getAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public CounterpartyResponse getById(UUID id) {
        return toResponse(counterpartyClient.getById(id));
    }

    public CounterpartyResponse create(CounterpartyRequest request) {
        return toResponse(counterpartyClient.create(toApiRequest(request)));
    }

    public CounterpartyResponse update(UUID id, CounterpartyUpdateRequest request) {
        return toResponse(counterpartyClient.update(id, toApiRequest(request)));
    }

    public void delete(UUID id) {
        counterpartyClient.delete(id);
    }

    private MoySkladApiCounterpartyRequest toApiRequest(CounterpartyUpdateRequest request) {
        return new MoySkladApiCounterpartyRequest(
                request.name(),
                request.companyType(),
                request.legalTitle(),
                request.legalAddress(),
                request.inn(),
                request.kpp(),
                request.email(),
                request.phone(),
                request.description()
        );
    }

    private MoySkladApiCounterpartyRequest toApiRequest(CounterpartyRequest request) {
        return new MoySkladApiCounterpartyRequest(
                request.name(),
                request.companyType(),
                request.legalTitle(),
                request.legalAddress(),
                request.inn(),
                request.kpp(),
                request.email(),
                request.phone(),
                request.description()
        );
    }

    private CounterpartyResponse toResponse(MoySkladApiCounterpartyResponse dto) {
        return new CounterpartyResponse(
                dto.id(),
                dto.name(),
                dto.email(),
                dto.phone(),
                dto.inn(),
                dto.description(),
                dto.archived()
        );
    }
}
