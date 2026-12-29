package com.point.api.establishment.web;

import com.point.api.common.web.PageResponse;
import com.point.api.establishment.service.EstablishmentQueryService;
import com.point.api.establishment.web.dto.EstablishmentDetailResponse;
import com.point.api.establishment.web.dto.EstablishmentSummaryResponse;
import com.point.api.common.security.AuthenticatedUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/establishments")
public class EstablishmentController {

    private final EstablishmentQueryService queryService;

    public EstablishmentController(EstablishmentQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public PageResponse<EstablishmentSummaryResponse> list(@RequestParam(required = false) String q,
                                                           @RequestParam(required = false) String category,
                                                           @RequestParam(required = false) Boolean openNow,
                                                           @RequestParam(required = false) String city,
                                                           @RequestParam(required = false) String state,
                                                           @RequestParam(required = false) Integer page,
                                                           @RequestParam(required = false) Integer size,
                                                           @AuthenticationPrincipal Jwt jwt) {
        return queryService.list(q, category, openNow, city, state, page, size, userId(jwt));
    }

    @GetMapping("/{id}")
    public EstablishmentDetailResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return queryService.get(id, userId(jwt));
    }

    /** Rotas públicas: sem token, o estado de check-in do usuário vem vazio. */
    private static UUID userId(Jwt jwt) {
        return jwt == null ? null : AuthenticatedUser.id(jwt);
    }
}
