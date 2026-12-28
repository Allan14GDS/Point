package com.point.api.event.web;

import com.point.api.common.security.AuthenticatedUser;
import com.point.api.common.web.PageResponse;
import com.point.api.event.service.CityAgendaService;
import com.point.api.event.web.dto.CityEventResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/events")
public class CityAgendaController {

    private final CityAgendaService agenda;

    public CityAgendaController(CityAgendaService agenda) {
        this.agenda = agenda;
    }

    /**
     * Público: agenda da cidade, cronológica e paginada. {@code window} = ALL (padrão) | TODAY | TOMORROW | WEEKEND
     * (no fuso de cada local); {@code type} = EVENT | LINEUP | PROMO. Com token, traz {@code myRsvpStatus}.
     */
    @GetMapping
    public PageResponse<CityEventResponse> list(@RequestParam(required = false) String window,
                                                @RequestParam(required = false) String type,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size,
                                                @AuthenticationPrincipal Jwt jwt) {
        return agenda.list(window, type, jwt == null ? null : AuthenticatedUser.id(jwt), page, size);
    }
}
