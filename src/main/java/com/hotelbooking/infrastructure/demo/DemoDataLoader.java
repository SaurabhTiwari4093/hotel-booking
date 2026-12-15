package com.hotelbooking.infrastructure.demo;

import com.hotelbooking.application.property.AddPropertyCommand;
import com.hotelbooking.application.property.AddPropertyCommand.NewRoomType;
import com.hotelbooking.application.property.PropertyService;
import com.hotelbooking.domain.common.Money;
import com.hotelbooking.domain.property.Amenity;
import com.hotelbooking.domain.property.Location;
import com.hotelbooking.domain.property.OwnerId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Onboards a small hotel chain and an independent homestay at startup, so the API can be tried at once.
 * The homestay has a single room, which makes double-booking easy to demonstrate.
 */
@Component
@ConditionalOnProperty(name = "hotel-booking.demo-data.enabled", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final PropertyService propertyService;

    public DemoDataLoader(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        OwnerId chainId = propertyService.registerOwner("Coastline Hotels Group").id();
        propertyService.addProperty(new AddPropertyCommand(chainId, "Coastline Residency",
                new Location("Bengaluru", "Indiranagar", "12 100 Feet Road"), 4,
                Set.of(Amenity.WIFI, Amenity.POOL, Amenity.GYM, Amenity.RESTAURANT, Amenity.AIR_CONDITIONING),
                List.of(new NewRoomType("Deluxe King", 2, 10, Money.of(4500)),
                        new NewRoomType("Family Suite", 4, 3, Money.of(8000)))));
        propertyService.addProperty(new AddPropertyCommand(chainId, "Coastline Beach Resort",
                new Location("Goa", "Calangute", "Beach Road"), 5,
                Set.of(Amenity.WIFI, Amenity.POOL, Amenity.SPA, Amenity.RESTAURANT, Amenity.AIRPORT_SHUTTLE),
                List.of(new NewRoomType("Sea View Double", 2, 8, Money.of(7500)),
                        new NewRoomType("Pool Villa", 6, 2, Money.of(18000)))));

        OwnerId homestayOwnerId = propertyService.registerOwner("Green Leaf Stays").id();
        propertyService.addProperty(new AddPropertyCommand(homestayOwnerId, "Green Leaf Homestay",
                new Location("Bengaluru", "Koramangala", "5th Block"), 3,
                Set.of(Amenity.WIFI, Amenity.PARKING, Amenity.BREAKFAST_INCLUDED, Amenity.PET_FRIENDLY),
                List.of(new NewRoomType("Garden Room", 2, 1, Money.of(2200)))));

        log.info("Demo data loaded: a chain with 2 properties and a homestay with 1. Try /swagger-ui.html");
    }
}
