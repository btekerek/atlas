package com.atlas.model.economy;

/**
 * Thrown when a deduction would bring the player's capital below zero.
 */

public class InsufficientFundsException extends Exception {

    private final long currentCapital;
    private final long requiredAmount;

    public InsufficientFundsException(long currentCapital, long requiredAmount) {
        super("Insufficient funds: required " + requiredAmount
            + " but only " + currentCapital + " available.");
        this.currentCapital = currentCapital;
        this.requiredAmount = requiredAmount;
    }

    public long getCurrentCapital() { return currentCapital; }
    public long getRequiredAmount() { return requiredAmount; }
}