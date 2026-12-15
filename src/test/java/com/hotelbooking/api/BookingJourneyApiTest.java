package com.hotelbooking.api;

import com.hotelbooking.infrastructure.config.TimeConfig;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Drives the five core operations over HTTP: onboard, discover, book, pay and cancel. */
@SpringBootTest(properties = "hotel-booking.demo-data.enabled=false")
@AutoConfigureMockMvc
class BookingJourneyApiTest {

    private static final LocalDate CHECK_IN = LocalDate.now(TimeConfig.PLATFORM_ZONE).plusDays(10);
    private static final LocalDate CHECK_OUT = CHECK_IN.plusDays(2);
    private static final String CITY = "Mysuru";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aGuestBooksPaysAndCancelsAndTheRoomComesBackOnSale() throws Exception {
        String ownerId = idOf(postJson("/api/owners", """
                {"name": "Palace View Stays"}
                """).andExpect(status().isCreated()));
        String propertyId = idOf(postJson("/api/owners/" + ownerId + "/properties", """
                {"name": "Palace View Homestay",
                 "location": {"city": "%s", "locality": "Chamundi Hill"},
                 "starRating": 3,
                 "amenities": ["WIFI", "PARKING"],
                 "roomTypes": [{"name": "Heritage Room", "capacity": 2, "totalRooms": 1, "nightlyRate": 3000}]}
                """.formatted(CITY)).andExpect(status().isCreated()));

        String searchResult = search().andExpect(status().isOk())
                .andExpect(jsonPath("$[*].propertyId", contains(propertyId)))
                .andExpect(jsonPath("$[0].availableRoomTypes[0].totalPrice").value(6000.0))
                .andReturn().getResponse().getContentAsString();
        String roomTypeId = JsonPath.read(searchResult, "$[0].availableRoomTypes[0].roomTypeId");

        String bookingJson = """
                {"propertyId": "%s", "roomTypeId": "%s", "guestName": "Asha", "guests": 2,
                 "checkIn": "%s", "checkOut": "%s"}
                """.formatted(propertyId, roomTypeId, CHECK_IN, CHECK_OUT);
        String bookingId = idOf(postJson("/api/bookings", bookingJson)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT")));

        postJson("/api/bookings", bookingJson)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ROOM_UNAVAILABLE"));
        search().andExpect(jsonPath("$", empty()));

        mockMvc.perform(post("/api/bookings/" + bookingId + "/payments")
                        .header("Idempotency-Key", "first-attempt")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"method": {"type": "UPI", "vpa": "asha@okbank"}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"));

        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.refundAmount").value(6000.0));

        search().andExpect(jsonPath("$[*].propertyId", contains(propertyId)));
    }

    @Test
    void invalidRequestsGetAProblemResponseWithAnErrorCode() throws Exception {
        postJson("/api/bookings", """
                {"guests": 2}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value(containsString("propertyId must not be blank")));

        mockMvc.perform(post("/api/bookings/any-booking/payments")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"method": {"type": "UPI", "vpa": "asha@okbank"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));

        mockMvc.perform(get("/api/bookings/no-such-booking"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    private ResultActions search() throws Exception {
        return mockMvc.perform(get("/api/properties/search")
                .param("city", CITY)
                .param("checkIn", CHECK_IN.toString())
                .param("checkOut", CHECK_OUT.toString())
                .param("guests", "2"));
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post(path).contentType(APPLICATION_JSON).content(json));
    }

    private static String idOf(ResultActions response) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
