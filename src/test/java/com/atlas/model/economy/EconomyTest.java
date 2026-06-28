    package com.atlas.model.economy;

    import java.time.Instant;
    import java.util.List;
    import java.util.concurrent.atomic.AtomicInteger;

    import org.junit.jupiter.api.BeforeEach;
    import org.junit.jupiter.api.Test;

    import static org.junit.jupiter.api.Assertions.*;

    class EconomyTest {

        private Economy economy;

        @BeforeEach
        void setUp() {
            economy = new Economy(10_000L);
        }

    @Test
    void initialCapitalIsSet() {
        assertEquals(10_000L, economy.getCapital());
    }

    @Test
    void earnIncreasesCapital() {
        economy.earn(5_000L, TransactionType.FREIGHT_DELIVERY);
        assertEquals(15_000L, economy.getCapital());
    }

    @Test
    void deductDecreasesCapital() throws InsufficientFundsException {
        economy.deduct(3_000L, TransactionType.ROAD_BUILD);
        assertEquals(7_000L, economy.getCapital());
    }

    @Test
    void deductExactlyToZeroSetsBankrupt() throws InsufficientFundsException {
        economy.deduct(10_000L, TransactionType.ROAD_BUILD);
        assertEquals(0L, economy.getCapital());
        assertTrue(economy.isBankrupt());
    }

    @Test
    void deductMoreThanCapitalThrows() {
        assertThrows(InsufficientFundsException.class, () ->
            economy.deduct(20_000L, TransactionType.ROAD_BUILD)
        );
    }

    @Test
    void capitalUnchangedAfterFailedDeduct() {
        try {
            economy.deduct(20_000L, TransactionType.ROAD_BUILD);
        } catch (InsufficientFundsException e) {
            // expected
        }
        assertEquals(10_000L, economy.getCapital());
    }

    @Test
    void notBankruptInitially() {
        assertFalse(economy.isBankrupt());
    }

    @Test
    void transactionLogRecordsEarn() {
        economy.earn(1_000L, TransactionType.PASSENGER_DELIVERY);
        assertEquals(1, economy.getTransactions().size());
        assertTrue(economy.getTransactions().get(0).isIncome());
    }

    @Test
    void transactionLogRecordsDeduct() throws InsufficientFundsException {
        economy.deduct(1_000L, TransactionType.VEHICLE_PURCHASE);
        assertEquals(1, economy.getTransactions().size());
        assertFalse(economy.getTransactions().get(0).isIncome());
    }

    @Test
    void totalIncomeCalculatedCorrectly() {
        economy.earn(2_000L, TransactionType.FREIGHT_DELIVERY);
        economy.earn(3_000L, TransactionType.PASSENGER_DELIVERY);
        assertEquals(5_000L, economy.getTotalIncome());
    }

    @Test
    void totalExpensesCalculatedCorrectly() throws InsufficientFundsException {
        economy.deduct(1_000L, TransactionType.ROAD_BUILD);
        economy.deduct(2_000L, TransactionType.GARAGE_BUILD);
        assertEquals(3_000L, economy.getTotalExpenses());
    }

    @Test
    void addListenerIgnoresNullListener() {
        economy.addListener(null);

        assertDoesNotThrow(() -> economy.earn(1, TransactionType.FREIGHT_DELIVERY));
    }

    @Test
    void listenersReceiveCapitalAndBankruptcyEvents() throws InsufficientFundsException {
        AtomicInteger capitalEvents = new AtomicInteger();
        AtomicInteger bankruptcyEvents = new AtomicInteger();
        economy.addListener(new EconomyListener() {
            @Override
            public void onCapitalChanged(long newCapital) {
                capitalEvents.incrementAndGet();
            }

            @Override
            public void onBankruptcy() {
                bankruptcyEvents.incrementAndGet();
            }
        });

        economy.earn(10, TransactionType.FREIGHT_DELIVERY);
        economy.deduct(10_010, TransactionType.ROAD_BUILD);

        assertTrue(capitalEvents.get() >= 2);
        assertEquals(1, bankruptcyEvents.get());
    }

    @Test
    void restoreStateReplacesAllFieldsAndTransactions() {
        Transaction tx = new Transaction(321, TransactionType.BRIDGE_BUILD, false, Instant.EPOCH);

        economy.restoreState(777, true, List.of(tx));

        assertEquals(777, economy.getCapital());
        assertTrue(economy.isBankrupt());
        assertEquals(1, economy.getTransactions().size());
        assertEquals(TransactionType.BRIDGE_BUILD, economy.getTransactions().get(0).getType());
    }

    @Test
    void transactionsListIsUnmodifiable() {
        assertThrows(UnsupportedOperationException.class, () ->
                economy.getTransactions().add(new Transaction(1, TransactionType.ROAD_BUILD, false)));
    }
}