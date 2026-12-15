package com.hotelbooking.api.owner;

import jakarta.validation.constraints.NotBlank;

public record RegisterOwnerRequest(@NotBlank String name) {
}
