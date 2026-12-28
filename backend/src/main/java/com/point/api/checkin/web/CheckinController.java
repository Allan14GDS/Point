package com.point.api.checkin.web;

import com.point.api.checkin.service.CheckinService;
import com.point.api.checkin.web.dto.CheckinRequest;
import com.point.api.checkin.web.dto.CheckinResponse;
import com.point.api.checkin.web.dto.CheckinSummaryResponse;
import com.point.api.common.security.AuthenticatedUser;
import com.point.api.checkin.web.dto.CheckinFeedResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/establishments/{establishmentId}/checkins")
public class CheckinController {

    private final CheckinService checkinService;

    public CheckinController(CheckinService checkinService) {
        this.checkinService = checkinService;
    }

    /** Autenticado; vibe (tags + legenda) opcional. 201 | 400 INVALID_VIBE_TAG | 403 ESTABLISHMENT_CLOSED / SUBSCRIPTION_INACTIVE | 409 ALREADY_CHECKED_IN. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckinResponse create(@PathVariable UUID establishmentId,
                                  @AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody(required = false) CheckinRequest request) {
        CheckinRequest body = request == null ? new CheckinRequest(null, null, null) : request;
        return checkinService.checkIn(establishmentId, AuthenticatedUser.id(jwt), body.isAnonymous(),
                body.vibeTags(), body.caption());
    }

    /** Público: check-ins não anônimos da noite operacional atual + resumo das vibes. Paginado. */
    @GetMapping
    public CheckinFeedResponse feed(@PathVariable UUID establishmentId,
                                    @RequestParam(required = false) Integer page,
                                    @RequestParam(required = false) Integer size) {
        return checkinService.feed(establishmentId, page, size);
    }

    /** Público (GET em /api/establishments/**); com token, informa também o check-in do usuário. */
    @GetMapping("/summary")
    public CheckinSummaryResponse summary(@PathVariable UUID establishmentId, @AuthenticationPrincipal Jwt jwt) {
        return checkinService.summary(establishmentId, jwt == null ? null : AuthenticatedUser.id(jwt));
    }
}
