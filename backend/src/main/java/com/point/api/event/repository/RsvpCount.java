package com.point.api.event.repository;

import com.point.api.event.domain.RsvpStatus;

import java.util.UUID;

public record RsvpCount(UUID eventId, RsvpStatus status, long total) {
}
