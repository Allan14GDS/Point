package com.point.api.event.web.dto;

import com.point.api.event.domain.RsvpStatus;
import jakarta.validation.constraints.NotNull;

public record RsvpRequest(@NotNull RsvpStatus status) {
}
