package com.point.api.establishment.domain;

import com.point.api.establishment.schedule.DailySchedule;
import com.point.api.establishment.schedule.ScheduleSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "establishment_regular_hours")
public class EstablishmentRegularHours {

    @Id
    private UUID id;

    @Column(name = "establishment_id", nullable = false)
    private UUID establishmentId;

    /** 0 = domingo ... 6 = sábado. */
    @Column(name = "day_of_week", nullable = false)
    private Short dayOfWeek;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "closes_next_day", nullable = false)
    private boolean closesNextDay;

    @Column(name = "is_closed", nullable = false)
    private boolean closed;

    protected EstablishmentRegularHours() {
    }

    /** Linha da grade semanal. {@code closesNextDay} é derivado ({@code close <= open}), como exige o CHECK do banco. */
    public static EstablishmentRegularHours of(UUID establishmentId, int dayOfWeek, LocalTime open, LocalTime close,
                                               boolean closed) {
        EstablishmentRegularHours h = new EstablishmentRegularHours();
        h.id = UUID.randomUUID();
        h.establishmentId = establishmentId;
        h.dayOfWeek = (short) dayOfWeek;
        h.closed = closed;
        h.openTime = closed ? null : open;
        h.closeTime = closed ? null : close;
        h.closesNextDay = !closed && !close.isAfter(open);
        return h;
    }

    /** Converte {@link DayOfWeek} (1=seg..7=dom) para o padrão do banco (0=dom..6=sáb). */
    public static short toDbDayOfWeek(DayOfWeek dayOfWeek) {
        return (short) (dayOfWeek.getValue() % 7);
    }

    public UUID getEstablishmentId() {
        return establishmentId;
    }

    public short getDayOfWeek() {
        return dayOfWeek;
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

    public DailySchedule toDailySchedule() {
        return closed
                ? DailySchedule.closed(ScheduleSource.REGULAR, null)
                : new DailySchedule(openTime, closeTime, closesNextDay, false, ScheduleSource.REGULAR, null);
    }
}
