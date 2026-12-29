package com.point.api.owner.service;

import com.point.api.common.web.Pages;
import com.point.api.checkin.service.CheckinStats;
import com.point.api.checkin.service.CheckinStatsService;
import com.point.api.common.error.ApiException;
import com.point.api.common.web.PageResponse;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.EstablishmentCategory;
import com.point.api.establishment.domain.EstablishmentRegularHours;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.repository.RegularHoursRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.establishment.web.dto.OperatingStatusResponse;
import com.point.api.establishment.web.dto.RegularHoursResponse;
import com.point.api.event.domain.EventPromo;
import com.point.api.event.repository.EventCount;
import com.point.api.event.repository.EventPromoRepository;
import com.point.api.owner.web.dto.OwnerEstablishmentDetail;
import com.point.api.owner.web.dto.OwnerEstablishmentSummary;
import com.point.api.owner.web.dto.UpdateProfileRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Painel do dono: lista com métricas da noite, detalhe e edição do perfil. */
@Service
public class OwnerEstablishmentService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    /** Ambiências aceitas (as mesmas que a descoberta exibe como badges). */
    public static final Set<String> AMBIENCE_TAGS = Set.of(
            "agitado", "musica_ao_vivo", "eletronica_dj", "intimista", "tranquilo", "familiar");

    private static final Set<String> REGIONS = Set.of("Africa", "America", "Antarctica", "Asia", "Atlantic",
            "Australia", "Europe", "Indian", "Pacific");

    private static final Pattern INSTAGRAM = Pattern.compile("^[A-Za-z0-9._]{1,30}$");

    private final OwnerAccess access;
    private final EstablishmentRepository establishmentRepository;
    private final OperatingHoursService operatingHoursService;
    private final CheckinStatsService checkinStatsService;
    private final EventPromoRepository eventRepository;
    private final RegularHoursRepository regularHoursRepository;
    private final Clock clock;

    public OwnerEstablishmentService(OwnerAccess access, EstablishmentRepository establishmentRepository,
                                     OperatingHoursService operatingHoursService, CheckinStatsService checkinStatsService,
                                     EventPromoRepository eventRepository, RegularHoursRepository regularHoursRepository,
                                     Clock clock) {
        this.access = access;
        this.establishmentRepository = establishmentRepository;
        this.operatingHoursService = operatingHoursService;
        this.checkinStatsService = checkinStatsService;
        this.eventRepository = eventRepository;
        this.regularHoursRepository = regularHoursRepository;
        this.clock = clock;
    }

    /** Locais do dono (qualquer assinatura) com status ao vivo, check-ins da noite e eventos vigentes — tudo em lote. */
    @Transactional(readOnly = true)
    public PageResponse<OwnerEstablishmentSummary> list(UUID ownerId, Integer page, Integer size) {
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_PAGE_SIZE : Math.clamp(size, 1, MAX_PAGE_SIZE);
        Instant now = clock.instant();

        Slice<Establishment> slice = establishmentRepository.findByOwnerId(ownerId,
                PageRequest.of(p, s, Sort.by("name").and(Sort.by("id"))));
        List<Establishment> places = slice.getContent();
        List<UUID> ids = places.stream().map(Establishment::getId).toList();

        Map<UUID, OperatingStatus> statuses = operatingHoursService.statusesAt(places, now);
        Map<UUID, LocalDate> nights = new HashMap<>();
        statuses.forEach((id, st) -> nights.put(id, st.operationalDate()));
        Map<UUID, CheckinStats> stats = checkinStatsService.statsFor(nights, null);
        Map<UUID, Long> events = ids.isEmpty() ? Map.of()
                : eventRepository.countCurrent(ids, now, now.minus(EventPromo.OPEN_ENDED_DURATION)).stream()
                .collect(Collectors.toMap(EventCount::establishmentId, EventCount::total));

        List<OwnerEstablishmentSummary> items = places.stream().map(e -> new OwnerEstablishmentSummary(
                e.getId(), e.getName(), e.getSlug(), e.getCategory(), e.getNeighborhood(), e.getCity(),
                e.getZoneId().getId(), e.getSubscriptionStatus().name(),
                OperatingStatusResponse.from(statuses.get(e.getId())),
                stats.getOrDefault(e.getId(), CheckinStats.NONE).count(),
                events.getOrDefault(e.getId(), 0L).intValue())).toList();
        return new PageResponse<>(items, p, s, slice.hasNext());
    }

    @Transactional(readOnly = true)
    public OwnerEstablishmentDetail detail(UUID establishmentId, UUID ownerId) {
        return toDetail(access.requireOwned(establishmentId, ownerId));
    }

    /** Edição parcial do perfil (ver {@link UpdateProfileRequest}). Valida cada campo com código de erro próprio. */
    @Transactional
    public OwnerEstablishmentDetail updateProfile(UUID establishmentId, UUID ownerId, UpdateProfileRequest r) {
        Establishment e = access.requireManageable(establishmentId, ownerId);

        String name = r.name() == null ? e.getName() : required(r.name(), "name", "O nome");
        String address = r.address() == null ? e.getAddress() : required(r.address(), "address", "O endereço");
        String category = r.category() == null ? e.getCategory() : parseCategory(r.category());
        String timezone = r.timezone() == null ? e.getZoneId().getId() : parseTimezone(r.timezone());
        String description = r.description() == null ? e.getDescription() : blankToNull(r.description());
        String neighborhood = r.neighborhood() == null ? e.getNeighborhood() : blankToNull(r.neighborhood());
        String menuUrl = r.menuUrl() == null ? e.getMenuUrl() : parseUrl(r.menuUrl());
        String instagram = r.instagramHandle() == null ? e.getInstagramHandle() : parseInstagram(r.instagramHandle());
        List<String> ambience = r.ambienceTags() == null ? e.getAmbienceTags() : parseAmbience(r.ambienceTags());

        e.updateProfile(name, description, neighborhood, address, menuUrl, instagram, ambience, category, timezone,
                clock.instant());
        establishmentRepository.saveAndFlush(e);
        return toDetail(e);
    }

    OwnerEstablishmentDetail toDetail(Establishment e) {
        Map<Integer, EstablishmentRegularHours> byDay = regularHoursRepository.findByEstablishmentId(e.getId()).stream()
                .collect(Collectors.toMap(h -> (int) h.getDayOfWeek(), h -> h));
        List<RegularHoursResponse> week = week(byDay);
        OperatingStatus status = operatingHoursService.statusAt(e, clock.instant());
        return new OwnerEstablishmentDetail(e.getId(), e.getName(), e.getSlug(), e.getCategory(), e.getPriceTier(),
                e.getDescription(), e.getAddress(), e.getNeighborhood(), e.getCity(), e.getState(),
                e.getZoneId().getId(), e.getAmbienceTags(), e.getInstagramHandle(), e.getMenuUrl(),
                e.getSubscriptionStatus().name(), e.getSubscriptionStatus().isServiceable(),
                OperatingStatusResponse.from(status), week);
    }

    /** Sempre 7 linhas (0 = domingo); dia sem linha = fechado. */
    static List<RegularHoursResponse> week(Map<Integer, EstablishmentRegularHours> byDay) {
        return IntStream.range(0, 7).mapToObj(dow -> {
            EstablishmentRegularHours h = byDay.get(dow);
            return h == null || h.isClosed()
                    ? new RegularHoursResponse(dow, true, null, null, false)
                    : new RegularHoursResponse(dow, false, h.getOpenTime(), h.getCloseTime(), h.isClosesNextDay());
        }).toList();
    }

    // --- validações de campo --------------------------------------------------------------------------------

    private static String required(String value, String field, String label) {
        String v = value.strip();
        if (v.isEmpty()) {
            throw ApiException.badRequest("INVALID_" + field.toUpperCase(Locale.ROOT), label + " não pode ficar em branco.");
        }
        return v;
    }

    private static String blankToNull(String value) {
        String v = value.strip();
        return v.isEmpty() ? null : v;
    }

    private static String parseCategory(String raw) {
        try {
            return EstablishmentCategory.valueOf(raw.strip().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_CATEGORY", "Categoria desconhecida: " + raw.strip());
        }
    }

    /** Só IANA de região/cidade (America/Recife): rejeita offsets ("+03:00", "Etc/GMT+3"), apelidos legados e lixo. */
    private static String parseTimezone(String raw) {
        String tz = raw.strip();
        try {
            if (ZoneId.getAvailableZoneIds().contains(tz) && REGIONS.contains(tz.split("/")[0])) {
                return ZoneId.of(tz).getId();
            }
        } catch (DateTimeException ignored) {
            // cai no erro abaixo
        }
        throw ApiException.badRequest("INVALID_TIMEZONE", "Fuso inválido. Use um nome IANA, ex.: America/Sao_Paulo.");
    }

    /** Link do cardápio: só http/https (vazio limpa). */
    private static String parseUrl(String raw) {
        String url = raw.strip();
        if (url.isEmpty()) {
            return null;
        }
        try {
            java.net.URI uri = java.net.URI.create(url);
            String scheme = uri.getScheme();
            if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null) {
                return url;
            }
        } catch (IllegalArgumentException ignored) {
            // cai no erro abaixo
        }
        throw ApiException.badRequest("INVALID_URL", "O link do cardápio deve começar com http:// ou https://.");
    }

    private static String parseInstagram(String raw) {
        String handle = raw.strip();
        if (handle.startsWith("@")) {
            handle = handle.substring(1);
        }
        if (handle.isEmpty()) {
            return null;
        }
        if (!INSTAGRAM.matcher(handle).matches()) {
            throw ApiException.badRequest("INVALID_INSTAGRAM", "Instagram inválido: use letras, números, '.' ou '_'.");
        }
        return handle;
    }

    private static List<String> parseAmbience(List<String> raw) {
        List<String> tags = raw.stream().filter(t -> t != null && !t.isBlank())
                .map(t -> t.strip().toLowerCase(Locale.ROOT)).distinct().toList();
        for (String tag : tags) {
            if (!AMBIENCE_TAGS.contains(tag)) {
                throw ApiException.badRequest("INVALID_AMBIENCE_TAG", "Ambiente desconhecido: " + tag);
            }
        }
        return tags;
    }
}
