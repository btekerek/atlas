package com.atlas.model.economy;

import java.time.Instant;

/**
 * Represents a single financial transaction — either an income or an expense.
 */
public class Transaction {

    private final long amount;
    private final TransactionType type;
    private final boolean isIncome;
    private final Instant timestamp;

    public Transaction(long amount, TransactionType type, boolean isIncome) {
        this(amount, type, isIncome, Instant.now());
    }

    /**
     * Full-fidelity constructor — used by the persistence layer to restore
     * transactions with their original timestamps rather than stamping them
     * at load time.
     */
    public Transaction(long amount, TransactionType type, boolean isIncome, Instant timestamp) {
        this.amount = amount;
        this.type = type;
        this.isIncome = isIncome;
        this.timestamp = timestamp;
    }

    public long getAmount() { return amount; }
    public TransactionType getType() { return type; }
    public boolean isIncome() { return isIncome; }
    public Instant getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return (isIncome ? "+" : "-") + amount + " [" + type + "] at " + timestamp;
    }
}