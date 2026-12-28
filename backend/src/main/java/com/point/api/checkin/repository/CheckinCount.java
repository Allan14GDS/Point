package com.point.api.checkin.repository;

import java.time.LocalDate;
import java.util.UUID;

public record CheckinCount(UUID establishmentId, LocalDate operationalDate, long total) {
}
