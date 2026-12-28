package com.point.api.checkin.web.dto;

import java.time.LocalDate;

/** Estado de check-in do local na noite operacional atual. Para visitante, {@code checkedIn} é sempre falso. */
public record CheckinSummaryResponse(LocalDate operationalDate, int count, boolean checkedIn, boolean anonymous) {
}
