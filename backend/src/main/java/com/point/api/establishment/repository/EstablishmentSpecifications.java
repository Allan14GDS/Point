package com.point.api.establishment.repository;

import com.point.api.establishment.domain.Establishment;
import com.point.api.establishment.domain.SubscriptionStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.Locale;

/** Filtros da descoberta que o banco consegue resolver (o status aberto/fechado é calculado em memória). */
public final class EstablishmentSpecifications {

    private static final String ACCENTED = "áàâãäéèêëíìîïóòôõöúùûüçñÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇÑ";
    private static final String PLAIN = "aaaaaeeeeiiiiooooouuuucnAAAAAEEEEIIIIOOOOOUUUUCN";
    /** Acentos soltos (texto em NFD): sem par em {@link #PLAIN}, o {@code translate} os apaga. */
    private static final String COMBINING_MARKS = "\u0300\u0301\u0302\u0303\u0308\u0327";

    private EstablishmentSpecifications() {
    }

    public static Specification<Establishment> subscriptionIn(Collection<SubscriptionStatus> statuses) {
        return (root, query, cb) -> root.get("subscriptionStatus").in(statuses);
    }

    public static Specification<Establishment> category(String category) {
        return (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    /** Mesma cidade, ignorando caixa, acentos e espaços sobrando dos dois lados. Igualdade: sem curingas. */
    public static Specification<Establishment> cityEquals(String city) {
        return (root, query, cb) -> cb.equal(fold(cb, root.get("city")), fold(cb, cb.literal(city)));
    }

    /** UF em maiúsculas, como o banco exige ({@code ck_establishments_state}). */
    public static Specification<Establishment> state(String state) {
        return (root, query, cb) -> cb.equal(root.get("state"), state.toUpperCase(Locale.ROOT));
    }

    /** {@code trim(regexp_replace(lower(translate(x, ...)), '\\s+', ' ', 'g'))}, só com funções nativas do Postgres. */
    private static Expression<String> fold(CriteriaBuilder cb, Expression<String> text) {
        Expression<String> plain = cb.function("translate", String.class,
                text, cb.literal(ACCENTED + COMBINING_MARKS), cb.literal(PLAIN));
        Expression<String> spaced = cb.function("regexp_replace", String.class,
                cb.lower(plain), cb.literal("\\s+"), cb.literal(" "), cb.literal("g"));
        return cb.trim(spaced);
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
