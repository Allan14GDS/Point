package com.point.api.auth.service;

import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt) {
}
