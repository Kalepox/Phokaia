package com.phokaia.transaction.services;

import com.phokaia.events.TransactionCompleted;
import com.phokaia.events.TransactionFailed;
import com.phokaia.transaction.dtos.TransactionDTO;
import com.phokaia.transaction.entities.Transaction;
import com.phokaia.transaction.entities.TransactionStatus;
import com.phokaia.transaction.exceptions.TransactionNotFoundException;
import com.phokaia.transaction.kafka.TransactionEventProducer;
import com.phokaia.transaction.repositories.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


 //Unit tests for transfer requests and status updates
 
@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionEventProducer eventProducer;

    @InjectMocks
    private TransactionService transactionService;

    private static TransactionDTO.TransferRequest transfer(String from, String to, String amount) {
        return new TransactionDTO.TransferRequest(from, to, new BigDecimal(amount));
    }

    private Transaction existingPending() {
        Transaction transaction = new Transaction("EURCUS00000001", "EURCUS00000002", new BigDecimal("30"));
        when(transactionRepository.findById(transaction.getTransactionId())).thenReturn(Optional.of(transaction));
        return transaction;
    }

    // ---------- requesting a transfer ----------

    @Test
    void requestSavesPendingTransactionAndPublishesEvent() {
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(call -> call.getArgument(0));

        TransactionDTO.Response response = transactionService.requestTransaction(transfer("EURCUS00000001", "EURCUS00000002", "30"));

        assertThat(response.status()).isEqualTo(TransactionStatus.PENDING);
        ArgumentCaptor<Transaction> published = ArgumentCaptor.forClass(Transaction.class);
        verify(eventProducer).publishRequested(published.capture());
        assertThat(published.getValue().getTransactionId()).isEqualTo(response.transactionId());
    }

    @Test
    void transferToSameAccountIsRejectedBeforeAnythingHappens() {
        assertThatThrownBy(() -> transactionService.requestTransaction(transfer("EURCUS00000001", "EURCUS00000001", "30")))
                .isInstanceOf(IllegalArgumentException.class);

        verify(transactionRepository, never()).save(any());
        verify(eventProducer, never()).publishRequested(any());
    }

    // ---------- results from account-service ----------

    @Test
    void completedEventMarksTransactionCompleted() {
        Transaction transaction = existingPending();

        transactionService.completeTransaction(new TransactionCompleted(
                transaction.getTransactionId(), "EURCUS00000001", "EURCUS00000002", new BigDecimal("30"), Instant.now()));

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
    }

    @Test
    void failedEventMarksTransactionFailedWithReason() {
        Transaction transaction = existingPending();

        transactionService.failTransaction(new TransactionFailed(
                transaction.getTransactionId(), "EURCUS00000001", "EURCUS00000002", new BigDecimal("30"),
                "Account EURCUS00000001 has insufficient funds", Instant.now()));

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(transaction.getFailureReason()).isEqualTo("Account EURCUS00000001 has insufficient funds");
    }

    @Test
    void duplicateResultEventIsIgnored() {
        Transaction transaction = existingPending();
        TransactionCompleted completed = new TransactionCompleted(
                transaction.getTransactionId(), "EURCUS00000001", "EURCUS00000002", new BigDecimal("30"), Instant.now());

        transactionService.completeTransaction(completed);
        transactionService.completeTransaction(completed);   // Kafka redelivery: must not throw

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
    }

    @Test
    void lateFailedEventCannotOverwriteCompleted() {
        Transaction transaction = existingPending();
        transaction.markCompleted();

        transactionService.failTransaction(new TransactionFailed(
                transaction.getTransactionId(), "EURCUS00000001", "EURCUS00000002", new BigDecimal("30"), "late", Instant.now()));

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(transaction.getFailureReason()).isNull();
    }

    @Test
    void unknownTransactionIdThrowsNotFound() {
        when(transactionRepository.findById("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getTransaction("nope"))
                .isInstanceOf(TransactionNotFoundException.class);
    }
}
