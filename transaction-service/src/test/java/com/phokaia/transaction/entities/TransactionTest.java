package com.phokaia.transaction.entities;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;


public class TransactionTest {

    private Transaction transaction;

    @BeforeEach 
    void setUp(){
        transaction = new Transaction("EURCUS00000001", "EURCUS00000002", new BigDecimal("30"));
    }

    @Test 
    void newTransactionIsPending(){
        assertEquals(TransactionStatus.PENDING, transaction.getStatus());
        assertEquals(transaction.getTransactionId().length(), 36);
        assertNull(transaction.getFailureReason());
    }


    @Test 
    void markCompletedSetsStatus(){
        transaction.markCompleted();
        assertEquals(TransactionStatus.COMPLETED, transaction.getStatus());
    }

    @Test 
    void markFailedStoresReason(){
        transaction.markFailed("Transaction failed as a test case");
        assertEquals(TransactionStatus.FAILED, transaction.getStatus());
        assertEquals("Transaction failed as a test case", transaction.getFailureReason());
    }

    @Test 
    void cannotCompleteTwice(){
        transaction.markCompleted();
         assertThatThrownBy(() -> transaction.markCompleted()).isInstanceOf(IllegalStateException.class);
    }

   @Test
    void cannotFailAfterCompleted(){
        transaction.markCompleted();
        assertThrows(IllegalStateException.class, () -> transaction.markFailed("too late"));
        assertEquals(TransactionStatus.COMPLETED, transaction.getStatus());   // still COMPLETED
        assertNull(transaction.getFailureReason());                            // no reason was stored
    }
}
