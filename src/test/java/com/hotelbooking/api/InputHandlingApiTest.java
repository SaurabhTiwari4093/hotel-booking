package com.hotelbooking.api;

import com.hotelbooking.domain.common.Guard;
import com.hotelbooking.infrastructure.config.TimeConfig;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Odd, oversized or loosely typed input gets a 4xx problem response or is safely ignored: never a 500, and
 * never a silent change of the value. The last test checks that the OpenAPI document describes what the
 * server really answers.
 */
@SpringBootTest(properties = "hotel-booking.demo-data.enabled=false")
@AutoConfigureMockMvc
class InputHandlingApiTest {

    private static final LocalDate CHECK_IN = LocalDate.now(TimeConfig.PLATFORM_ZONE).plusDays(10);

    @Autowired
    private MockMvc mockMvc;

    static Stream<Arguments> searchParameters() {
        return Stream.of(
                Arguments.of("amenities", "WIFI,", 200),            // trailing comma binds an empty entry
                Arguments.of("guests[0]", "1", 200),                // indexed names are ignored, not bound
                Arguments.of("minPrice.scale", "3", 200),           // so are dotted ones
                Arguments.of("locality", "Koramangala", 200),       // a locality alone, without a city
                Arguments.of("minPrice", "10.001", 400),            // amounts stop at paise
                Arguments.of("minPrice", "1e30000000", 400),        // rejected before any arithmetic
                Arguments.of("minPrice", "1e2147483647", 400));     // even where an int would overflow
    }

    @ParameterizedTest(name = "{0}={1} -> {2}")
    @MethodSource("searchParameters")
    void searchParameters(String name, String value, int expectedStatus) throws Exception {
        mockMvc.perform(get("/api/properties/search")
                        .param("checkIn", CHECK_IN.toString())
                        .param("checkOut", CHECK_IN.plusDays(2).toString())
                        .param("guests", "2")
                        .param(name, value))
                .andExpect(status().is(expectedStatus));
    }

    static Stream<Arguments> invalidProperties() {
        String roomType = """
                {"name": "Room %d", "capacity": 2, "totalRooms": 1, "nightlyRate": 2000}""";
        String tooManyRoomTypes = IntStream.rangeClosed(1, 51).mapToObj(roomType::formatted)
                .collect(Collectors.joining(","));
        return Stream.of(
                Arguments.of("fractional star rating", property("4.99", "[\"WIFI\"]", roomType.formatted(1))),
                Arguments.of("amenity given as a number", property("4", "[1]", roomType.formatted(1))),
                Arguments.of("null amenity", property("4", "[\"WIFI\", null]", roomType.formatted(1))),
                Arguments.of("51 room types", property("4", "[]", tooManyRoomTypes)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidProperties")
    void invalidPropertiesAreRejected(String description, String propertyJson) throws Exception {
        String ownerId = JsonPath.read(postJson("/api/owners", "{\"name\": \"Lake View Stays\"}")
                .andReturn().getResponse().getContentAsString(), "$.id");

        postJson("/api/owners/" + ownerId + "/properties", propertyJson)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").exists());
    }

    @Test
    void namesMustBeShortSingleLineText() throws Exception {
        postJson("/api/owners", "{\"name\": \"" + "x".repeat(Guard.MAX_TEXT_LENGTH + 1) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("owner name must be at most 200 characters"));
        postJson("/api/owners", "{\"name\": \"Evil Inn\\n2026-12-14 INFO forged log line\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("owner name must not contain control characters, line breaks or direction overrides"));
    }

    @Test
    void anOversizedBodyIsRejectedWhileItIsRead() throws Exception {
        postJson("/api/owners", "{\"name\": \"Big Inn\", \"junk\": [" + "1,".repeat(40_000) + "1]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    @Test
    void onlyJsonBodiesAreAccepted() throws Exception {
        mockMvc.perform(post("/api/owners").contentType("application/yaml").content("name: Yaml Inn"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    @Test
    void aDateFieldTakesADateNotATimestamp() throws Exception {
        postJson("/api/bookings", """
                {"propertyId": "p", "roomTypeId": "r", "guestName": "Asha", "guests": 2,
                 "checkIn": "%sT23:30:00Z", "checkOut": "%s"}
                """.formatted(CHECK_IN, CHECK_IN.plusDays(2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    @Test
    void anUnknownRouteIsNotFound() throws Exception {
        mockMvc.perform(get("/api/no-such-route"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void theOpenApiDocumentMatchesTheServer() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/bookings'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/owners'].post.responses['201']").exists())
                .andExpect(jsonPath("$.components.schemas.PaymentMethodRequest.discriminator.mapping.CARD")
                        .value("#/components/schemas/Card"));
    }

    private static String property(String starRating, String amenities, String roomTypes) {
        return """
                {"name": "Lake View Homestay", "location": {"city": "Udaipur", "locality": "Ambamata"},
                 "starRating": %s, "amenities": %s, "roomTypes": [%s]}
                """.formatted(starRating, amenities, roomTypes);
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(APPLICATION_JSON).content(json));
    }

    @Test
    void aKeySentTwiceIsRejected() throws Exception {
        postJson("/api/owners", "{\"name\": \"Lake Inn\", \"name\": \"Hill Inn\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    @Test
    void aNumberSentAsTextIsRejected() throws Exception {
        postJson("/api/bookings", """
                {"propertyId": "%s", "roomTypeId": "%s", "guestName": "Asha", "guests": "2",
                 "checkIn": "%s", "checkOut": "%s"}""".formatted(UUID.randomUUID(), UUID.randomUUID(),
                CHECK_IN, CHECK_IN.plusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }
}
