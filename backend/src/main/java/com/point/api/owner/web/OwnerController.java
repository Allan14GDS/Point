package com.point.api.owner.web;

import com.point.api.common.security.AuthenticatedUser;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.web.dto.TonightOverrideResponse;
import com.point.api.event.web.dto.EventResponse;
import com.point.api.owner.service.OwnerEstablishmentService;
import com.point.api.owner.service.OwnerEventService;
import com.point.api.owner.service.OwnerHoursService;
import com.point.api.owner.web.dto.CreateEventRequest;
import com.point.api.owner.web.dto.OverrideRequest;
import com.point.api.owner.web.dto.OwnerEstablishmentDetail;
import com.point.api.owner.web.dto.OwnerEstablishmentSummary;
import com.point.api.owner.web.dto.OwnerHoursResponse;
import com.point.api.owner.web.dto.ReplaceHoursRequest;
import com.point.api.owner.web.dto.UpdateProfileRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Painel B2B. Só ESTABLISHMENT_OWNER ou ADMIN (senão 403 FORBIDDEN) e, em cada operação, só no que o
 * usuário possui (403 FORBIDDEN); alterações exigem assinatura ACTIVE/TRIAL (403 SUBSCRIPTION_INACTIVE).
 */
@RestController
@RequestMapping("/api/owner/establishments")
@PreAuthorize("hasAnyRole('ESTABLISHMENT_OWNER','ADMIN')")
public class OwnerController {

    private final OwnerEstablishmentService establishments;
    private final OwnerHoursService hours;
    private final OwnerEventService events;

    public OwnerController(OwnerEstablishmentService establishments, OwnerHoursService hours, OwnerEventService events) {
        this.establishments = establishments;
        this.hours = hours;
        this.events = events;
    }

    @GetMapping
    public PageResponse<OwnerEstablishmentSummary> list(@AuthenticationPrincipal Jwt jwt,
                                                        @RequestParam(required = false) Integer page,
                                                        @RequestParam(required = false) Integer size) {
        return establishments.list(AuthenticatedUser.id(jwt), page, size);
    }

    @GetMapping("/{id}")
    public OwnerEstablishmentDetail detail(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return establishments.detail(id, AuthenticatedUser.id(jwt));
    }

    @PatchMapping("/{id}")
    public OwnerEstablishmentDetail update(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody UpdateProfileRequest request) {
        return establishments.updateProfile(id, AuthenticatedUser.id(jwt), request);
    }

    @PutMapping("/{id}/hours")
    public OwnerHoursResponse replaceHours(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody ReplaceHoursRequest request) {
        return hours.replaceHours(id, AuthenticatedUser.id(jwt), request);
    }

    @GetMapping("/{id}/overrides")
    public PageResponse<TonightOverrideResponse> overrides(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                                           @RequestParam(required = false) Integer page,
                                                           @RequestParam(required = false) Integer size) {
        return hours.listOverrides(id, AuthenticatedUser.id(jwt), page, size);
    }

    /** Cria (201) ou atualiza (200) a exceção da data. */
    @PostMapping("/{id}/overrides")
    public ResponseEntity<TonightOverrideResponse> upsertOverride(@PathVariable UUID id,
                                                                  @AuthenticationPrincipal Jwt jwt,
                                                                  @Valid @RequestBody OverrideRequest request) {
        OwnerHoursService.UpsertResult result = hours.upsertOverride(id, AuthenticatedUser.id(jwt), request);
        return ResponseEntity.status(result.updated() ? HttpStatus.OK : HttpStatus.CREATED).body(result.override());
    }

    @DeleteMapping("/{id}/overrides/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOverride(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                               @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        hours.deleteOverride(id, AuthenticatedUser.id(jwt), date);
    }

    @GetMapping("/{id}/events")
    public PageResponse<EventResponse> events(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                              @RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        return events.list(id, AuthenticatedUser.id(jwt), page, size);
    }

    @PostMapping("/{id}/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse createEvent(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody CreateEventRequest request) {
        return events.create(id, AuthenticatedUser.id(jwt), request);
    }

    @DeleteMapping("/{id}/events/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable UUID id, @PathVariable UUID eventId, @AuthenticationPrincipal Jwt jwt) {
        events.delete(id, AuthenticatedUser.id(jwt), eventId);
    }
}
