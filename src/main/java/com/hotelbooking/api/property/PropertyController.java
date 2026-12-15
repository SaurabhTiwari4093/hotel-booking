package com.hotelbooking.api.property;

import com.hotelbooking.application.property.PropertyService;
import com.hotelbooking.application.search.PropertySearchService;
import com.hotelbooking.domain.property.PropertyId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/properties")
@Tag(name = "Discovery", description = "Search and browse properties")
public class PropertyController {

    private final PropertyService propertyService;
    private final PropertySearchService propertySearchService;

    public PropertyController(PropertyService propertyService, PropertySearchService propertySearchService) {
        this.propertyService = propertyService;
        this.propertySearchService = propertySearchService;
    }

    /**
     * Binds the search parameters through the record's constructor only. Otherwise Spring also tries to bind
     * leftover names such as {@code guests[0]} or {@code minPrice.scale} as properties, which fails with a 500.
     */
    @InitBinder
    void bindSearchByConstructorOnly(WebDataBinder binder) {
        binder.setDeclarativeBinding(true);
    }

    @GetMapping("/search")
    @Operation(summary = "Find properties with a room free for the whole stay, cheapest first. "
            + "Leave out city and locality to browse every available property")
    public List<PropertySearchResultResponse> search(@Valid @ParameterObject PropertySearchRequest request) {
        return propertySearchService.search(request.toCriteria()).stream()
                .map(PropertySearchResultResponse::from)
                .toList();
    }

    @GetMapping("/{propertyId}")
    @Operation(summary = "Get a property with its room types")
    public PropertyResponse getProperty(@PathVariable String propertyId) {
        return PropertyResponse.from(propertyService.getProperty(new PropertyId(propertyId)));
    }
}
