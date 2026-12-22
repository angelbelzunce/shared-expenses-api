package com.angelbelzunce.ingresos_y_gastos.service;

import com.angelbelzunce.ingresos_y_gastos.dto.PaymentRequest;
import com.angelbelzunce.ingresos_y_gastos.dto.PaymentResponse;
import com.angelbelzunce.ingresos_y_gastos.enums.PaymentStatus;

import java.util.List;

public interface PaymentService {

    PaymentResponse findById(Long id, Long currentUserId);
    List<PaymentResponse> findPaymentsByGroup(Long groupId, Long userId, PaymentStatus paymentStatus);
    PaymentResponse create(PaymentRequest request, Long userId);
    PaymentResponse update(Long id, Long userId, PaymentRequest request);
    void delete(Long id, Long userId);
    void leave(Long paymentId, Long currentUserId);

}
