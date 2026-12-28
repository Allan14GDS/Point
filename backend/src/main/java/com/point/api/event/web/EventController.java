package com.point.api.event.web;

import com.point.api.common.security.AuthenticatedUser;
import com.point.api.common.web.PageResponse;
import com.point.api.event.service.EventService;
import com.point.api.event.web.dto.EventResponse;
import com.point.api.event.web.dto.RsvpRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/establishments/{establishmentId}/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    /** Público (GET em /api/establishments/**): vigentes e futuros, cronológico. Com token, traz {@code myRsvpStatus}. */
    @GetMapping
    public PageResponse<EventResponse> list(@PathVariable UUID establishmentId,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size,
                                            @AuthenticationPrincipal Jwt jwt) {
        return eventService.list(establishmentId, jwt == null ? null : AuthenticatedUser.id(jwt), page, size);
    }

    /** Autenticado. Registra ou troca o RSVP. 404 EVENT_NOT_FOUND | 409 EVENT_ENDED | 403 SUBSCRIPTION_INACTIVE. */
    @PutMapping("/{eventId}/rsvp")
    public EventResponse rsvp(@PathVariable UUID establishmentId, @PathVariable UUID eventId,
                              @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RsvpRequest request) {
        return eventService.rsvp(establishmentId, eventId, AuthenticatedUser.id(jwt), request.status());
    }

    /** Autenticado. Remove o RSVP (idempotente) e devolve o evento atualizado. */
    @DeleteMapping("/{eventId}/rsvp")
    public EventResponse removeRsvp(@PathVariable UUID establishmentId, @PathVariable UUID eventId,
                                    @AuthenticationPrincipal Jwt jwt) {
        return eventService.removeRsvp(establishmentId, eventId, AuthenticatedUser.id(jwt));
    }
}
