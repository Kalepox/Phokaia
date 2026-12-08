package com.phokaia.account.entities;

import com.phokaia.account.exceptions.CurrencyMismatchException;
import com.phokaia.account.exceptions.InsufficientFundsException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AccountTest {

    private Account account;

    @BeforeEach 
    void setUp(){
        Customer customer = new Customer("John", "Miller", "CUS00000001");
        account = new Account(customer, "EUR");
        account.addMoney(new BigDecimal("100"));
    }

    @Test 
    void newAccountStartsWithZeroBalance(){
        Account fresh = new Account( new Customer("Aurora", "Rossi", "CUS00000002"), "EUR");
        assertThat(fresh.getBalance()).isEqualByComparingTo("0");
    }


    @Test
    void withdrawMoreThanBalanceThrowsAndKeepsBalance() {
        assertThatThrownBy(() -> account.withdrawMoney(new BigDecimal("150"))).isInstanceOf(InsufficientFundsException.class);
        assertThat(account.getBalance()).isEqualByComparingTo("100");   
    }

    @Test 
    void addMoneyIncreasesBalance(){
        //100 + 100 = 200
        account.addMoney(new BigDecimal("100"));
        assertMoney("200", account.getBalance());
    }

    @Test 
    void addZeroOrNegativeThrows(){
        assertThrows(IllegalArgumentException.class, ()-> account.addMoney(BigDecimal.ZERO));

        assertThrows(IllegalArgumentException.class, ()-> account.addMoney(new BigDecimal("-10")));
    }

    @Test 
    void withdrawReducesBalance(){
        // 100 - 50 = 50
        account.withdrawMoney(new BigDecimal("50"));
        assertMoney("50", account.getBalance());
    }

    @Test 
    void withdrawExactBalanceLeavesZero(){
        account.withdrawMoney(account.getBalance());
        assertMoney("0", account.getBalance());
    }

    @Test
    void transferMovesMoneyBetweenAccounts() {
        // 100 - 75 = 25
        Account recipientEUR = new Account(new Customer("Mario", "Bianco", "CUS00000003"), "EUR");
        account.makeTransfer(recipientEUR, new BigDecimal("75"));
        assertMoney("75", recipientEUR.getBalance());
        assertMoney("25", account.getBalance());
    }

    @Test
    void transferBetweenCurrenciesThrowsAndChangesNothing() {
        Account recipientUSD = new Account(new Customer("Mario", "Bianco", "CUS00000003"), "USD");
        assertThrows(CurrencyMismatchException.class, ()-> account.makeTransfer(recipientUSD, new BigDecimal("20")));
        assertMoney("0", recipientUSD.getBalance());
        assertMoney("100", account.getBalance());
    }

    @Test
    void accountCodeIsCurrencyPlusCustomerCode() {
        assertEquals("EURCUS00000001", account.getAccountCode());
    }

    @Test
    void generatedCustomerCodeHasExpectedFormat() {
        assertTrue(Customer.generateCustomerCode().matches("CUS\\d{8}"));
    }

    // Compares money by value only 50, 50.0 and 50.00 all count as equal
    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
            "expected " + expected + " but was " + actual);
    }
}
