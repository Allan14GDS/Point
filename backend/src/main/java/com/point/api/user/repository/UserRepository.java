package com.point.api.user.repository;

import com.point.api.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Usa o índice único ux_users_email_lower; passe o e-mail já em minúsculas. */
    @Query("select u from User u where lower(u.email) = :email")
    Optional<User> findByNormalizedEmail(@Param("email") String normalizedEmail);

    @Query("select count(u) > 0 from User u where lower(u.email) = :email")
    boolean existsByNormalizedEmail(@Param("email") String normalizedEmail);

    boolean existsByUsername(String username);
}
