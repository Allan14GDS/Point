package com.point.api.establishment.repository;

import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.Locale;

/** Filtros da descoberta que o banco consegue resolver (o status aberto/fechado é calculado em memória). */
public final class EstablishmentSpecifications {

    private EstablishmentSpecifications() {
    }

    public static Specification<Establishment> subscriptionIn(Collection<SubscriptionStatus> statuses) {
        return (root, query, cb) -> root.get("subscriptionStatus").in(statuses);
    }

    public static Specification<Establishment> category(String category) {
        return (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    /** Trecho (sem diferenciar maiúsculas) no nome, bairro ou cidade. {@code %}, {@code _} e {@code \} são literais. */
    public static Specification<Establishment> textMatches(String text) {
        String escaped = text.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String pattern = "%" + escaped + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("name")), pattern, '\\'),
                cb.like(cb.lower(root.get("neighborhood")), pattern, '\\'),
                cb.like(cb.lower(root.get("city")), pattern, '\\'));
    }
}
