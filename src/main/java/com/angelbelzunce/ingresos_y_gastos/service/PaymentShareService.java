package com.angelbelzunce.ingresos_y_gastos.service;

import com.angelbelzunce.ingresos_y_gastos.dto.PaymentShareResponse;
import com.angelbelzunce.ingresos_y_gastos.dto.UserShareResponse;

import java.util.List;

public interface PaymentShareService {

    List<UserShareResponse> findSharesByUserId(Long userId);

    List<PaymentShareResponse> findByPaymentId(Long paymentId, Long currentUserId);

    PaymentShareResponse findByPaymentIdAndUserId(Long paymentId, Long userId, Long currentUserId);

    PaymentShareResponse settle(Long paymentId, Long shareUserId, Long currentUserId);

    PaymentShareResponse confirmSettle(Long paymentId, Long shareUserId, Long currentUserId);

    PaymentShareResponse rejectSettle(Long paymentId, Long shareUserId, Long currentUserId);

    PaymentShareResponse undoConfirmedShare(Long paymnetId, Long shareUserId, Long currentUserId);

}
