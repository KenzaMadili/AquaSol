package com.aquasol.farm.farm;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class FarmService {

    private final FarmRepository repository;

    public FarmService(FarmRepository repository) {
        this.repository = repository;
    }

    public FarmResponse create(Long ownerId, FarmRequest request) {
        Farm farm = new Farm(request.name().trim(), request.location().trim(), request.areaHectares(), ownerId);
        return FarmResponse.from(repository.save(farm));
    }

    @Transactional(readOnly = true)
    public List<FarmResponse> list(Long ownerId) {
        return repository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
                .map(FarmResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public FarmResponse get(Long ownerId, Long id) {
        return FarmResponse.from(findOwned(ownerId, id));
    }

    public FarmResponse update(Long ownerId, Long id, FarmRequest request) {
        Farm farm = findOwned(ownerId, id);
        farm.update(request.name().trim(), request.location().trim(), request.areaHectares());
        return FarmResponse.from(repository.save(farm));
    }

    public void delete(Long ownerId, Long id) {
        repository.delete(findOwned(ownerId, id));
    }

    private Farm findOwned(Long ownerId, Long id) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new FarmNotFoundException(id));
    }
}
