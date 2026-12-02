package com.angelbelzunce.ingresos_y_gastos.exception;

public class OtherUserDataException extends RuntimeException {
    public OtherUserDataException(Long currentUserId, Long requestedUserId) {
        super("User with id " + currentUserId + " cannot access the data of user with id " + requestedUserId);
    }
}
