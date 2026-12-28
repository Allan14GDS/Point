package com.point.api.auth.web.dto;

import com.point.api.common.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_.]{3,30}$",
                message = "deve ter de 3 a 30 caracteres: letras, números, '_' ou '.'") String username,
        @NotBlank @Email @Size(max = 254) String email,
        // BCrypt usa no máximo 72 bytes (não caracteres): acentos/emoji ocupam mais de 1 byte em UTF-8.
        @NotBlank @Size(min = 8) @MaxUtf8Bytes(72) String password) {
}
