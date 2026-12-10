package com.phokaia.account.entities;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CustomerTest {

    @Test
    void constructorStoresGivenValues() {
        Customer customer = new Customer("Aurora", "Rossi", "CUS00000002");

        assertEquals("Aurora", customer.getName());
        assertEquals("Rossi", customer.getSurname());
        assertEquals("CUS00000002", customer.getCustomerCode());
    }

    @Test
    void generatedCustomerCodeHasExpectedFormat() {
        // CUS12345678
        assertTrue(Customer.generateCustomerCode().matches("CUS\\d{8}"));
    }

    @Test
    void generatedCodesAlwaysHaveTheFormatIncludingLeadingZeros() {
        // the number is random, repeat so small numbers also come up
        for (int i = 0; i < 1_000; i++) {
            String code = Customer.generateCustomerCode();
            assertTrue(code.matches("CUS\\d{8}"), "bad code: " + code);
        }
    }

    @Test
    void generatedCodesAreMostlyUnique() {
        // 100 million possible codes: 1000 draws should practically never collide.
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            codes.add(Customer.generateCustomerCode());
        }
        assertTrue(codes.size() > 990, "too many duplicates: only " + codes.size() + " unique codes");
    }
}
