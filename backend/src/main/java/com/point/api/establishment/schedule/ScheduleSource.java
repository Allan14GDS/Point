package com.point.api.establishment.schedule;

/** De onde veio o horário efetivo de uma data. */
public enum ScheduleSource {
    /** Horário padrão semanal. */
    REGULAR,
    /** Exceção cadastrada para a data específica (tem prioridade). */
    OVERRIDE,
    /** Nada configurado: tratado como fechado. */
    NONE
}
