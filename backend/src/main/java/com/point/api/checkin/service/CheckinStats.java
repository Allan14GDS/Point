package com.point.api.checkin.service;

/** Pessoas no local na noite operacional e se o usuário (quando identificado) já fez check-in nela. */
public record CheckinStats(int count, boolean checkedIn, boolean anonymous) {

    public static final CheckinStats NONE = new CheckinStats(0, false, false);
}
