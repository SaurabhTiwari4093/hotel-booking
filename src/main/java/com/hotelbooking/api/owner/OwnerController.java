package com.hotelbooking.api.owner;

import com.hotelbooking.api.property.PropertyResponse;
import com.hotelbooking.application.property.PropertyService;
import com.hotelbooking.domain.property.Owner;
import com.hotelbooking.domain.property.OwnerId;
import com.hotelbooking.domain.property.Property;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/owners")
@Tag(name = "Onboarding", description = "Owner accounts and the properties they list")
public class OwnerController {

    private final PropertyService propertyService;

    public OwnerController(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register an owner account: an independent hotel or a chain")
    public ResponseEntity<OwnerResponse> registerOwner(@Valid @RequestBody RegisterOwnerRequest request) {
        Owner owner = propertyService.registerOwner(request.name());
        return ResponseEntity.created(URI.create("/api/owners/" + owner.id())).body(OwnerResponse.from(owner));
    }

    @GetMapping("/{ownerId}")
    @Operation(summary = "Get an owner account")
    public OwnerResponse getOwner(@PathVariable String ownerId) {
        return OwnerResponse.from(propertyService.getOwner(new OwnerId(ownerId)));
    }

    @PostMapping(path = "/{ownerId}/properties", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Onboard a property with its room types under an owner account")
    public ResponseEntity<PropertyResponse> addProperty(@PathVariable String ownerId,
                                                        @Valid @RequestBody AddPropertyRequest request) {
        Property property = propertyService.addProperty(request.toCommand(new OwnerId(ownerId)));
        return ResponseEntity.created(URI.create("/api/properties/" + property.id()))
                .body(PropertyResponse.from(property));
    }

    @GetMapping("/{ownerId}/properties")
    @Operation(summary = "List every property an owner manages")
    public List<PropertyResponse> listProperties(@PathVariable String ownerId) {
        return propertyService.propertiesOf(new OwnerId(ownerId)).stream().map(PropertyResponse::from).toList();
    }
}
