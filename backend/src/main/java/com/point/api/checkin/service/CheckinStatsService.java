package com.point.api.checkin.service;

import com.point.api.checkin.domain.Checkin;
import com.point.api.checkin.repository.CheckinCount;
import com.point.api.checkin.repository.CheckinRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Leitura em lote de contagem/estado de check-in, usada pela descoberta (sem N+1). */
@Service
public class CheckinStatsService {

    private final CheckinRepository checkinRepository;

    public CheckinStatsService(CheckinRepository checkinRepository) {
        this.checkinRepository = checkinRepository;
    }

    /**
     * @param nightByEstablishment noite operacional atual de cada local (cada um no seu fuso)
     * @param userId               usuário logado, ou nulo para visitante
     */
    @Transactional(readOnly = true)
    public Map<UUID, CheckinStats> statsFor(Map<UUID, LocalDate> nightByEstablishment, UUID userId) {
        if (nightByEstablishment.isEmpty()) {
            return Map.of();
        }
        var ids = nightByEstablishment.keySet();
        var dates = new HashSet<>(nightByEstablishment.values()); // no máximo 3 datas distintas

        Map<UUID, Long> counts = new HashMap<>();
        for (CheckinCount c : checkinRepository.countByNights(ids, dates)) {
            // A consulta cruza ids x datas; só vale a data operacional do próprio local.
            if (c.operationalDate().equals(nightByEstablishment.get(c.establishmentId()))) {
                counts.put(c.establishmentId(), c.total());
            }
        }
        Map<UUID, Checkin> mine = new HashMap<>();
        if (userId != null) {
            List<Checkin> found = checkinRepository
                    .findByUserIdAndEstablishmentIdInAndOperationalDateIn(userId, ids, dates);
            for (Checkin c : found) {
                if (c.getOperationalDate().equals(nightByEstablishment.get(c.getEstablishmentId()))) {
                    mine.put(c.getEstablishmentId(), c);
                }
            }
        }

        Map<UUID, CheckinStats> result = new HashMap<>();
        for (UUID id : ids) {
            Checkin own = mine.get(id);
            result.put(id, new CheckinStats(counts.getOrDefault(id, 0L).intValue(),
                    own != null, own != null && own.isAnonymous()));
        }
        return result;
    }
}
