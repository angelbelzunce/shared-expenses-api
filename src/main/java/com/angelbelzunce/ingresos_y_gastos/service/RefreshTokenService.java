package com.angelbelzunce.ingresos_y_gastos.service;


import com.angelbelzunce.ingresos_y_gastos.entity.User;

public interface RefreshTokenService {

    String create(User user);
    void deleteAllByUser(Long userId);
    User consume(String rawToken);
    void revoke(String rawToken);


}
