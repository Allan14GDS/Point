package com.point.api.event.domain;

/**
 * Janela de datas da agenda da cidade. Sempre calculada no fuso IANA de cada estabelecimento (a noite de um
 * bar de Guarapari e a de um bar de Manaus não viram no mesmo instante).
 *
 * <ul>
 *   <li>{@code ALL}: tudo que está vigente;</li>
 *   <li>{@code TODAY}: começa hoje ou já está em andamento (começou antes e ainda não terminou);</li>
 *   <li>{@code TOMORROW}: começa amanhã;</li>
 *   <li>{@code WEEKEND}: começa no sábado/domingo do fim de semana corrente (se hoje é domingo, inclui o sábado
 *       que ainda esteja rolando) ou, nos demais dias, no próximo.</li>
 * </ul>
 */
public enum AgendaWindow {
    ALL, TODAY, TOMORROW, WEEKEND
}
