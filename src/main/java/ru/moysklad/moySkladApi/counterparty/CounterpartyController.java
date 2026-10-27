package ru.moysklad.moySkladApi.counterparty;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.moysklad.moySkladApi.counterparty.dto.CounterpartyRequest;
import ru.moysklad.moySkladApi.counterparty.dto.CounterpartyResponse;
import ru.moysklad.moySkladApi.counterparty.dto.CounterpartyUpdateRequest;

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
