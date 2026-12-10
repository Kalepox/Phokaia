package com.phokaia.notification.services;

import com.phokaia.events.TransactionCompleted;
import com.phokaia.events.TransactionFailed;
import com.phokaia.notification.entities.Notification;
import com.phokaia.notification.entities.NotificationType;
import com.phokaia.notification.repositories.NotificationRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


 //Unit tests for turning transfer results into notifications: no Spring, no database, no Kafka.
 

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Captor
    private ArgumentCaptor<List<Notification>> savedList;

    @Captor
    private ArgumentCaptor<Notification> savedOne;

    private static final TransactionCompleted COMPLETED = new TransactionCompleted(
            "tx-1", "EURCUS00000001", "EURCUS00000002", new BigDecimal("30"), Instant.now());

    private static final TransactionFailed FAILED = new TransactionFailed(
            "tx-2", "EURCUS00000001", "EURCUS00000002", new BigDecimal("500"),
            "Account EURCUS00000001 has insufficient funds", Instant.now());

    @Test
    void completedTransferNotifiesSenderAndRecipient() {
        when(notificationRepository.existsByTransactionId("tx-1")).thenReturn(false);

        notificationService.handleCompleted(COMPLETED);

        verify(notificationRepository).saveAll(savedList.capture());
        List<Notification> notifications = savedList.getValue();
        assertThat(notifications).hasSize(2);

        Notification sent = notifications.get(0);
        assertThat(sent.getAccountCode()).isEqualTo("EURCUS00000001");
        assertThat(sent.getNotificationType()).isEqualTo(NotificationType.TRANSFER_SENT);
        assertThat(sent.getMessage()).isEqualTo("You sent 30 to EURCUS00000002");

        Notification received = notifications.get(1);
        assertThat(received.getAccountCode()).isEqualTo("EURCUS00000002");
        assertThat(received.getNotificationType()).isEqualTo(NotificationType.TRANSFER_RECEIVED);
        assertThat(received.getMessage()).isEqualTo("You received 30 from EURCUS00000001");
    }

    @Test
    void failedTransferNotifiesOnlyTheSenderWithReason() {
        when(notificationRepository.existsByTransactionId("tx-2")).thenReturn(false);

        notificationService.handleFailed(FAILED);

        verify(notificationRepository).save(savedOne.capture());
        Notification notification = savedOne.getValue();
        assertThat(notification.getAccountCode()).isEqualTo("EURCUS00000001");
        assertThat(notification.getNotificationType()).isEqualTo(NotificationType.TRANSFER_FAILED);
        assertThat(notification.getMessage())
                .isEqualTo("Your transfer of 500 to EURCUS00000002 failed: Account EURCUS00000001 has insufficient funds");
        verify(notificationRepository, never()).saveAll(any());
    }

    @Test
    void duplicateCompletedEventCreatesNothing() {
        when(notificationRepository.existsByTransactionId("tx-1")).thenReturn(true);

        notificationService.handleCompleted(COMPLETED);

        verify(notificationRepository, never()).saveAll(any());
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void duplicateFailedEventCreatesNothing() {
        when(notificationRepository.existsByTransactionId("tx-2")).thenReturn(true);

        notificationService.handleFailed(FAILED);

        verify(notificationRepository, never()).save(any());
    }
}
