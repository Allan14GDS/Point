package com.point.api.common.error;

import org.springframework.http.HttpStatus;

/** Erro de negócio com status HTTP e código estável para o frontend tratar. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException notFound(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    /** Sem permissão (role ou posse do recurso). */
    public static ApiException forbidden(String message) {
        return new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    /** Assinatura PAST_DUE/CANCELED: o local não está disponível na plataforma. */
    public static ApiException subscriptionInactive() {
        return new ApiException(HttpStatus.FORBIDDEN, "SUBSCRIPTION_INACTIVE",
                "Este estabelecimento não está disponível no momento (assinatura inativa).");
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
