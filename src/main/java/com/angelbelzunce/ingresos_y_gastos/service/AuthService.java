package com.angelbelzunce.ingresos_y_gastos.service;

import com.angelbelzunce.ingresos_y_gastos.dto.LoginRequest;
import com.angelbelzunce.ingresos_y_gastos.dto.LoginResponse;
import com.angelbelzunce.ingresos_y_gastos.dto.RefreshRequest;

public interface AuthService {

    LoginResponse login(LoginRequest request);
    LoginResponse refresh(RefreshRequest request);
    void logout(RefreshRequest request);
}
