package com.phokaia.account.services;

import com.phokaia.account.entities.Account;
import com.phokaia.account.entities.Customer;
import com.phokaia.account.entities.ProcessedTransaction;
import com.phokaia.account.repositories.AccountRepository;
import com.phokaia.account.repositories.ProcessedTransactionRepository;
import com.phokaia.events.TransactionCompleted;
import com.phokaia.events.TransactionFailed;
import com.phokaia.events.TransactionRequested;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


// Unit tests for the Kafka transfer processing: no Spring, no database.
// The repositories are Mockito mocks; the accounts are real entities, so the money rules really run.
 
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private ProcessedTransactionRepository processedTransactionRepository;

    @InjectMocks                      // creates TransferService and passes the two mocks into its constructor
    private TransferService transferService;

    private Account sender;           // EURCUS00000001  balance 100
    private Account recipient;        // EURCUS00000002  balance 0

    @BeforeEach
    void setUp() {
        sender = new Account(new Customer("John", "Miller", "CUS00000001"), "EUR");
        sender.addMoney(new BigDecimal("100"));
        recipient = new Account(new Customer("Aurora", "Rossi", "CUS00000002"), "EUR");
    }

    private static TransactionRequested request(String from, String to, String amount) {
        return new TransactionRequested("tx-1", from, to, new BigDecimal(amount), Instant.now());
    }

    private void accountsExist() {
        when(accountRepository.findById("EURCUS00000001")).thenReturn(Optional.of(sender));
        when(accountRepository.findById("EURCUS00000002")).thenReturn(Optional.of(recipient));
    }

    @Test
    void successfulTransferMovesMoneyAndReturnsCompleted() {
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        accountsExist();

        Optional<Object> result = transferService.processTransfer(request("EURCUS00000001", "EURCUS00000002", "30"));

        assertThat(result).containsInstanceOf(TransactionCompleted.class);
        assertThat(sender.getBalance()).isEqualByComparingTo("70");
        assertThat(recipient.getBalance()).isEqualByComparingTo("30");
    }

    @Test
    void transferIsRecordedAsProcessed() {
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        accountsExist();

        transferService.processTransfer(request("EURCUS00000001", "EURCUS00000002", "30"));

        // capture what was saved, to check it's the right transaction id
        ArgumentCaptor<ProcessedTransaction> saved = ArgumentCaptor.forClass(ProcessedTransaction.class);
        verify(processedTransactionRepository).save(saved.capture());
        assertThat(saved.getValue().getTransactionId()).isEqualTo("tx-1");
    }

    @Test
    void duplicateEventIsSkippedAndMovesNoMoney() {
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(true);   // already processed

        Optional<Object> result = transferService.processTransfer(request("EURCUS00000001", "EURCUS00000002", "30"));

        assertThat(result).isEmpty();
        verify(accountRepository, never()).findById(anyString());  
        verify(processedTransactionRepository, never()).save(any());
        assertThat(sender.getBalance()).isEqualByComparingTo("100");
    }

    @Test
    void insufficientFundsReturnsFailedAndMovesNoMoney() {
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        accountsExist();

        Optional<Object> result = transferService.processTransfer(request("EURCUS00000001", "EURCUS00000002", "500"));

        assertThat(result).containsInstanceOf(TransactionFailed.class);
        TransactionFailed failed = (TransactionFailed) result.orElseThrow();
        assertThat(failed.reason()).contains("insufficient funds");
        assertThat(sender.getBalance()).isEqualByComparingTo("100");
        assertThat(recipient.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void failedTransferIsStillRecordedAsProcessed() {
        // a delivered failed event must not be retried it's recorded just like a success
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        accountsExist();

        transferService.processTransfer(request("EURCUS00000001", "EURCUS00000002", "500"));

        verify(processedTransactionRepository).save(any(ProcessedTransaction.class));
    }

    @Test
    void unknownAccountReturnsFailedWithReason() {
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        when(accountRepository.findById("EURCUS00000001")).thenReturn(Optional.of(sender));
        when(accountRepository.findById("EURCUS99999999")).thenReturn(Optional.empty());

        Optional<Object> result = transferService.processTransfer(request("EURCUS00000001", "EURCUS99999999", "30"));

        TransactionFailed failed = (TransactionFailed) result.orElseThrow();
        assertThat(failed.reason()).isEqualTo("Account EURCUS99999999 not found");
        assertThat(sender.getBalance()).isEqualByComparingTo("100");
    }

    @Test
    void currencyMismatchReturnsFailed() {
        Account usdAccount = new Account(new Customer("Mario", "Bianco", "CUS00000003"), "USD");
        when(processedTransactionRepository.existsById("tx-1")).thenReturn(false);
        when(accountRepository.findById("EURCUS00000001")).thenReturn(Optional.of(sender));
        when(accountRepository.findById("USDCUS00000003")).thenReturn(Optional.of(usdAccount));

        Optional<Object> result = transferService.processTransfer(request("EURCUS00000001", "USDCUS00000003", "30"));

        TransactionFailed failed = (TransactionFailed) result.orElseThrow();
        assertThat(failed.reason()).contains("EUR").contains("USD");
        assertThat(sender.getBalance()).isEqualByComparingTo("100");
    }
}
