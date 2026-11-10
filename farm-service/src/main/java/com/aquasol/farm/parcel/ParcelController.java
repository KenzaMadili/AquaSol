package com.aquasol.farm.parcel;

import java.util.List;

import com.aquasol.farm.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** CRUD des parcelles d'une exploitation. Le proprietaire vient TOUJOURS du JWT. */
@RestController
@RequestMapping("/api/farms/{farmId}/parcels")
public class ParcelController {

    private final ParcelService service;

    public ParcelController(ParcelService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                                 @Valid @RequestBody ParcelRequest request) {
        return service.create(user.id(), farmId, request);
    }

    @GetMapping
    public List<ParcelResponse> list(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId) {
        return service.list(user.id(), farmId);
    }

    @GetMapping("/{parcelId}")
    public ParcelResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                              @PathVariable Long parcelId) {
        return service.get(user.id(), farmId, parcelId);
    }

    @PutMapping("/{parcelId}")
    public ParcelResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                                 @PathVariable Long parcelId, @Valid @RequestBody ParcelRequest request) {
        return service.update(user.id(), farmId, parcelId, request);
    }

    @DeleteMapping("/{parcelId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                       @PathVariable Long parcelId) {
        service.delete(user.id(), farmId, parcelId);
    }
}
