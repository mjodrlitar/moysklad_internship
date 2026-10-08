package ru.moysklad.moySkladApi.counterparty;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class CounterpartyController {
    private final CounterpartyService counterpartyService;

    public CounterpartyController(CounterpartyService counterpartyService) {
        this.counterpartyService = counterpartyService;
    }

    @GetMapping("/api/counterparties")
    public List<CounterpartyResponse> getAll() {
        return counterpartyService.getAll();
    }

    @GetMapping("/api/counterparties/{id}")
    public CounterpartyResponse getById(@PathVariable UUID id) {
        return counterpartyService.getById(id);
    }

    @PostMapping("/api/counterparties")
    public ResponseEntity<CounterpartyResponse> create(@RequestBody CounterpartyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(counterpartyService.create(request));
    }

    @PutMapping("/api/counterparties/{id}")
    public CounterpartyResponse update(@PathVariable UUID id, @RequestBody CounterpartyRequest request) {
        return counterpartyService.update(id, request);
    }

    @DeleteMapping("/api/counterparties/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        counterpartyService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
