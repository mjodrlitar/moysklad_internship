package ru.moysklad.moySkladApi.organization;

import org.springframework.stereotype.Service;

import java.util.List;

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
