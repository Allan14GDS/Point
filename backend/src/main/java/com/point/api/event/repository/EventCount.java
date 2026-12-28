package com.point.api.event.repository;

import java.util.UUID;

public record EventCount(UUID establishmentId, long total) {
}
