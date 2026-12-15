package com.hotelbooking.api.booking;

import com.hotelbooking.application.booking.BookingService;
import com.hotelbooking.application.cancellation.CancellationService;
import com.hotelbooking.domain.booking.Booking;
import com.hotelbooking.domain.booking.BookingId;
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

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Bookings", description = "Book a room, then pay for or cancel the booking")
public class BookingController {

    private final BookingService bookingService;
    private final CancellationService cancellationService;

    public BookingController(BookingService bookingService, CancellationService cancellationService) {
        this.bookingService = bookingService;
        this.cancellationService = cancellationService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Hold a room for a stay; the booking waits for payment until holdExpiresAt")
    public ResponseEntity<BookingResponse> createBooking(@Valid @RequestBody CreateBookingRequest request) {
        Booking booking = bookingService.createBooking(request.toCommand());
        return ResponseEntity.created(URI.create("/api/bookings/" + booking.id())).body(BookingResponse.from(booking));
    }

    @GetMapping("/{bookingId}")
    @Operation(summary = "Get a booking")
    public BookingResponse getBooking(@PathVariable String bookingId) {
        return BookingResponse.from(bookingService.getBooking(new BookingId(bookingId)));
    }

    @PostMapping("/{bookingId}/cancel")
    @Operation(summary = "Cancel a booking before check-in, refund per the cancellation policy and free the room")
    public BookingResponse cancelBooking(@PathVariable String bookingId) {
        return BookingResponse.from(cancellationService.cancel(new BookingId(bookingId)));
    }
}
