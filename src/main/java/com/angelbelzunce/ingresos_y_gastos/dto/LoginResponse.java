package com.angelbelzunce.ingresos_y_gastos.dto;

public record LoginResponse(
        String accessToken,
        String refreshToken
) {
}
