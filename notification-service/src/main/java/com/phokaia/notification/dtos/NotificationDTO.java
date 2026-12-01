package com.phokaia.notification.dtos;

import com.phokaia.notification.entities.*;
import java.time.Instant;


public final class NotificationDTO {

    private NotificationDTO() { }

    public record Response(
            Long id,
            String accountCode,
            String transactionId,
            NotificationType type,
            String message,
            Instant createdAt
    ) {
        public static Response from(Notification notification) {
            return new Response(
                notification.getNotificationId(),
                notification.getAccountCode(),
                notification.getTransactionId(),
                notification.getNotificationType(),
                notification.getMessage(),
                notification.getCreatedAt()
            );
        }
    }
}