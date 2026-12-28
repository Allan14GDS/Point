package com.point.api.establishment.domain;

import com.point.api.establishment.schedule.DailySchedule;
import com.point.api.establishment.schedule.ScheduleSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "establishment_hour_overrides")
public class EstablishmentHourOverride {

    @Id
    private UUID id;

    @Column(name = "establishment_id", nullable = false)
    private UUID establishmentId;

    /** Data operacional (a noite) em que a exceção começa. */
    @Column(name = "override_date", nullable = false)
    private LocalDate overrideDate;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "closes_next_day", nullable = false)
    private boolean closesNextDay;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    @Column
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EstablishmentHourOverride() {
    }

    public UUID getEstablishmentId() {
        return establishmentId;
    }

    public LocalDate getOverrideDate() {
        return overrideDate;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public boolean isClosesNextDay() {
        return closesNextDay;
    }

    public boolean isClosed() {
        return closed;
    }

    public String getReason() {
        return reason;
    }

    public DailySchedule toDailySchedule() {
        return closed
                ? DailySchedule.closed(ScheduleSource.OVERRIDE, reason)
                : new DailySchedule(openTime, closeTime, closesNextDay, false, ScheduleSource.OVERRIDE, reason);
    }
}
