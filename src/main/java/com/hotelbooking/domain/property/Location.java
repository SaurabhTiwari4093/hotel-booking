package com.hotelbooking.domain.property;

import com.hotelbooking.domain.common.Guard;

public record Location(String city, String locality, String addressLine) {

    public Location {
        city = Guard.notBlank(city, "city");
        locality = Guard.notBlank(locality, "locality");
        addressLine = addressLine == null ? "" : Guard.plainText(addressLine, "addressLine");
    }

    public boolean isInCity(String cityName) {
        return city.equalsIgnoreCase(cityName.strip());
    }

    public boolean isInLocality(String localityName) {
        return locality.equalsIgnoreCase(localityName.strip());
    }
}
