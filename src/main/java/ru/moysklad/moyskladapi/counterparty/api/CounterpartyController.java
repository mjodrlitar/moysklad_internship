package ru.moysklad.moyskladapi.counterparty.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyRequest;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyResponse;
import ru.moysklad.moyskladapi.counterparty.api.dto.CounterpartyUpdateRequest;
import ru.moysklad.moyskladapi.counterparty.application.CounterpartyService;

import java.util.List;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/counterparties")
public class CounterpartyController {
    private final CounterpartyService counterpartyService;

    public CounterpartyController(CounterpartyService counterpartyService) {
        this.counterpartyService = counterpartyService;
    }

    @GetMapping
    public List<CounterpartyResponse> getAll() {
        return counterpartyService.getAll();
    }

    @GetMapping("/{id}")
    public CounterpartyResponse getById(@PathVariable UUID id) {
        return counterpartyService.getById(id);
    }

    @PostMapping
    public ResponseEntity<CounterpartyResponse> create(@Valid @RequestBody CounterpartyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(counterpartyService.create(request));
    }

    @PutMapping("/{id}")
    public CounterpartyResponse update(@PathVariable UUID id,
                                       @Valid @RequestBody CounterpartyUpdateRequest request) {
        return counterpartyService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        counterpartyService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
