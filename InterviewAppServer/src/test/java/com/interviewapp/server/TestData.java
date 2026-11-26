package com.interviewapp.server;

import com.interviewapp.server.model.BookingDetails;
import com.interviewapp.server.model.Customer;
import com.interviewapp.server.model.ExtraFeature;
import com.interviewapp.server.model.PaymentType;

import java.util.Set;

/**
 * Shared test fixtures.
 */
public final class TestData {

    public static final Customer CUSTOMER = new Customer("Jane Doe", "+48 123 456 789", "jane@example.com");

    public static final BookingDetails BOOKING =
            new BookingDetails(CUSTOMER, PaymentType.SMILES, Set.of(ExtraFeature.WASH_AFTER_USE));

    private TestData() {
    }
}
