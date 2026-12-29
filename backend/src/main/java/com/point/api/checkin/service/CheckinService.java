package com.point.api.checkin.service;

import com.point.api.common.web.Pages;
import com.point.api.checkin.domain.Checkin;
import com.point.api.checkin.domain.VibeTags;
import com.point.api.checkin.repository.CheckinRepository;
import com.point.api.checkin.web.dto.CheckinFeedItem;
import com.point.api.checkin.web.dto.CheckinFeedResponse;
import com.point.api.checkin.web.dto.VibeCountResponse;
import com.point.api.checkin.web.dto.CheckinResponse;
import com.point.api.checkin.web.dto.CheckinSummaryResponse;
import com.point.api.common.error.ApiException;
import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.repository.EstablishmentRepository;
import com.point.api.establishment.schedule.OperatingHoursService;
import com.point.api.establishment.schedule.OperatingStatus;
import com.point.api.user.domain.User;
import com.point.api.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Check-ins por noite operacional.
 *
 * <ul>
 *   <li>Só com assinatura ACTIVE/TRIAL (403 {@code SUBSCRIPTION_INACTIVE}) e com o local ABERTO
 *       (403 {@code ESTABLISHMENT_CLOSED}): a noite vem do {@link OperatingHoursService}, no fuso do local,
 *       então 01:30 de sábado ainda é a noite de sexta.</li>
 *   <li>Um por usuário/local/noite: o segundo devolve 409 {@code ALREADY_CHECKED_IN}, inclusive em
 *       requisições simultâneas (a constraint do banco é a barreira final e é traduzida).</li>
 *   <li>Anônimo: a contagem (e as vibes agregadas) incluem a pessoa, mas nenhuma API expõe a identidade.</li>
 *   <li>Vibe opcional: até 3 tags de {@link VibeTags#ALLOWED} e legenda de até 280 caracteres.</li>
 * </ul>
 */
@Service
public class CheckinService {

    public static final int DEFAULT_FEED_SIZE = 20;
    public static final int MAX_FEED_SIZE = 50;
    static final int TOP_VIBES = 5;

    private final EstablishmentRepository establishmentRepository;
    private final OperatingHoursService operatingHoursService;
    private final CheckinRepository checkinRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public CheckinService(EstablishmentRepository establishmentRepository,
                          OperatingHoursService operatingHoursService,
                          CheckinRepository checkinRepository,
                          UserRepository userRepository,
                          Clock clock) {
        this.establishmentRepository = establishmentRepository;
        this.operatingHoursService = operatingHoursService;
        this.checkinRepository = checkinRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional
    public CheckinResponse checkIn(UUID establishmentId, UUID userId, boolean anonymous,
                                   List<String> rawTags, String rawCaption) {
        List<String> tags = normalizeTags(rawTags);
        String caption = normalizeCaption(rawCaption);
        Establishment establishment = findEstablishment(establishmentId);
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        OperatingStatus status = operatingHoursService.statusAt(establishment, now);
        if (!status.open()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ESTABLISHMENT_CLOSED",
                    "%s está fechado agora. O check-in abre junto com o local.".formatted(establishment.getName()));
        }
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Usuário do token não encontrado.");
        }

        var night = status.operationalDate();
        if (checkinRepository.findByUserIdAndEstablishmentIdAndOperationalDate(userId, establishmentId, night).isPresent()) {
            throw alreadyCheckedIn();
        }
        Checkin saved;
        try {
            saved = checkinRepository.saveAndFlush(new Checkin(userId, establishmentId, night, anonymous, tags, caption, now));
        } catch (DataIntegrityViolationException ex) {
            // Duas requisições simultâneas passaram pela checagem acima: vale a constraint do banco.
            // Qualquer outra violação segue como está (409 INTEGRITY_VIOLATION).
            String cause = ex.getMostSpecificCause().getMessage();
            if (cause != null && cause.contains("uq_checkins_user_place_night")) {
                throw alreadyCheckedIn();
            }
            throw ex;
        }
        int count = (int) checkinRepository.countByEstablishmentIdAndOperationalDate(establishmentId, night);
        return new CheckinResponse(saved.getId(), night, saved.isAnonymous(), saved.getVibeTags(), saved.getCaption(),
                saved.getCreatedAt(), count);
    }

    /** Contagem da noite operacional atual e, se {@code userId} != nulo, o check-in dele. */
    @Transactional(readOnly = true)
    public CheckinSummaryResponse summary(UUID establishmentId, UUID userId) {
        Establishment establishment = findEstablishment(establishmentId);
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        var night = operatingHoursService.statusAt(establishment, clock.instant()).operationalDate();
        int count = (int) checkinRepository.countByEstablishmentIdAndOperationalDate(establishmentId, night);
        var mine = userId == null
                ? java.util.Optional.<Checkin>empty()
                : checkinRepository.findByUserIdAndEstablishmentIdAndOperationalDate(userId, establishmentId, night);
        return new CheckinSummaryResponse(night, count, mine.isPresent(), mine.map(Checkin::isAnonymous).orElse(false));
    }

    /**
     * Feed público da noite operacional atual + resumo (total, anônimos, vibes mais marcadas).
     * Check-ins anônimos só entram nos números, nunca na lista.
     */
    @Transactional(readOnly = true)
    public CheckinFeedResponse feed(UUID establishmentId, Integer page, Integer size) {
        Establishment establishment = findEstablishment(establishmentId);
        if (!establishment.getSubscriptionStatus().isServiceable()) {
            throw ApiException.subscriptionInactive();
        }
        int p = Pages.index(page);
        int s = size == null ? DEFAULT_FEED_SIZE : Math.clamp(size, 1, MAX_FEED_SIZE);
        var night = operatingHoursService.statusAt(establishment, clock.instant()).operationalDate();
        ZoneId zone = establishment.getZoneId();

        Slice<Checkin> slice = checkinRepository.findByEstablishmentIdAndOperationalDateAndAnonymousFalse(
                establishmentId, night,
                PageRequest.of(p, s, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))));
        Map<UUID, User> authors = userRepository
                .findAllById(slice.getContent().stream().map(Checkin::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<CheckinFeedItem> items = slice.getContent().stream()
                .filter(c -> authors.containsKey(c.getUserId()))
                .map(c -> new CheckinFeedItem(c.getId(), authors.get(c.getUserId()).getUsername(),
                        authors.get(c.getUserId()).getName(), c.getCreatedAt().atZone(zone).toOffsetDateTime(),
                        c.getVibeTags(), c.getCaption()))
                .toList();

        int total = (int) checkinRepository.countByEstablishmentIdAndOperationalDate(establishmentId, night);
        int anonymous = (int) checkinRepository.countByEstablishmentIdAndOperationalDateAndAnonymousTrue(establishmentId, night);
        List<VibeCountResponse> top = checkinRepository.topVibes(establishmentId, night, TOP_VIBES).stream()
                .map(v -> new VibeCountResponse(v.getTag(), v.getTotal())).toList();
        return new CheckinFeedResponse(night, zone.getId(), total, anonymous, top, items, p, s, slice.hasNext());
    }

    /** Remove repetidas/em branco, normaliza e confere o vocabulário e o limite. */
    private static List<String> normalizeTags(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> tags = raw.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(t -> t.strip().toLowerCase(Locale.ROOT))
                .distinct().toList();
        for (String tag : tags) {
            if (!VibeTags.ALLOWED.contains(tag)) {
                throw ApiException.badRequest("INVALID_VIBE_TAG", "Tag de clima desconhecida: " + tag);
            }
        }
        if (tags.size() > VibeTags.MAX_PER_CHECKIN) {
            throw ApiException.badRequest("TOO_MANY_VIBE_TAGS",
                    "Escolha no máximo %d tags de clima.".formatted(VibeTags.MAX_PER_CHECKIN));
        }
        return tags;
    }

    private static String normalizeCaption(String raw) {
        String caption = raw == null ? "" : raw.strip();
        if (caption.length() > VibeTags.MAX_CAPTION_LENGTH) {
            throw ApiException.badRequest("CAPTION_TOO_LONG",
                    "A legenda deve ter no máximo %d caracteres.".formatted(VibeTags.MAX_CAPTION_LENGTH));
        }
        return caption.isEmpty() ? null : caption;
    }

    private Establishment findEstablishment(UUID id) {
        return establishmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("ESTABLISHMENT_NOT_FOUND", "Estabelecimento não encontrado."));
    }

    private static ApiException alreadyCheckedIn() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_CHECKED_IN",
                "Você já fez check-in neste local nesta noite.");
    }
}
