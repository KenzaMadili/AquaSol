package com.aquasol.farm.crop;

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

/** Association des cultures aux parcelles. Le proprietaire vient TOUJOURS du JWT. */
@RestController
@RequestMapping("/api/farms/{farmId}/parcels/{parcelId}/crops")
public class ParcelCropController {

    private final ParcelCropService service;

    public ParcelCropController(ParcelCropService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelCropResponse create(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                                     @PathVariable Long parcelId, @Valid @RequestBody ParcelCropRequest request) {
        return service.create(user.id(), farmId, parcelId, request);
    }

    @GetMapping
    public List<ParcelCropResponse> list(@AuthenticationPrincipal AuthenticatedUser user,
                                         @PathVariable Long farmId, @PathVariable Long parcelId) {
        return service.list(user.id(), farmId, parcelId);
    }

    @GetMapping("/{cropId}")
    public ParcelCropResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                                  @PathVariable Long parcelId, @PathVariable Long cropId) {
        return service.get(user.id(), farmId, parcelId, cropId);
    }

    @PutMapping("/{cropId}")
    public ParcelCropResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                                     @PathVariable Long parcelId, @PathVariable Long cropId,
                                     @Valid @RequestBody ParcelCropRequest request) {
        return service.update(user.id(), farmId, parcelId, cropId, request);
    }

    @DeleteMapping("/{cropId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long farmId,
                       @PathVariable Long parcelId, @PathVariable Long cropId) {
        service.delete(user.id(), farmId, parcelId, cropId);
    }
}
