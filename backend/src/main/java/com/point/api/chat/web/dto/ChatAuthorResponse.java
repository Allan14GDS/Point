package com.point.api.chat.web.dto;

import java.util.UUID;

public record ChatAuthorResponse(UUID id, String name, String username) {
}
