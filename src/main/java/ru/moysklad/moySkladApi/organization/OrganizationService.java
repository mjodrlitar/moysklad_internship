package ru.moysklad.moySkladApi.organization;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class OrganizationService {
    private final OrganizationClient organizationClient;

    public OrganizationService(OrganizationClient c) {
        this.organizationClient = c;
    }

    public List<OrganizationResponse> getAll() {
        return organizationClient.getAllOrganizations().stream()
                .map(this::toResponse)
                .toList();
    }

    public OrganizationResponse getById(UUID id) {
        return toResponse(organizationClient.getOrganizationById(id));
    }

    public OrganizationResponse toResponse(MoySkladApiOrganizationDto dto) {
        return new OrganizationResponse(
                dto.id(),
                dto.shared(),
                dto.name(),
                dto.legalTitle(),
                dto.archived(),
                dto.email()
        );
    }
}
