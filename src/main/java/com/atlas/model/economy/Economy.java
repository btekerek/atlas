package com.atlas.model.economy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages the player's capital, transaction history, and bankruptcy state.
 */
public class Economy {

    public static final long STARTING_CAPITAL = 100_000L;

    private long capital;
    private boolean bankrupt;
    private final List<Transaction> transactions;
    private final List<EconomyListener> listeners;

    public Economy() {
        this.capital = STARTING_CAPITAL;
        this.bankrupt = false;
        this.transactions = new ArrayList<>();
        this.listeners = new ArrayList<>();
    }

    public Economy(long startingCapital) {
        this.capital = startingCapital;
        this.bankrupt = false;
        this.transactions = new ArrayList<>();
        this.listeners = new ArrayList<>();
    }

    /**
     * Deducts the given amount from capital.
     * Sets bankrupt flag if capital drops to zero or below.
     *
     * @throws InsufficientFundsException if capital is less than the amount
     */
    public void deduct(long amount, TransactionType type) throws InsufficientFundsException {
        if (amount > capital) {
            throw new InsufficientFundsException(capital, amount);
        }
        capital -= amount;
        transactions.add(new Transaction(amount, type, false));
        notifyCapitalChanged();
        if (capital <= 0) {
            bankrupt = true;
            notifyBankruptcy();
        }
    }

    /**
     * Adds the given amount to capital.
     */
    public void earn(long amount, TransactionType type) {
        capital += amount;
        transactions.add(new Transaction(amount, type, true));
        notifyCapitalChanged();
    }

    /**
     * Registers a listener to receive economy state updates.
     */
    public void addListener(EconomyListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public long getCapital() { return capital; }
    public boolean isBankrupt() { return bankrupt; }

    /**
     * Restores the economy from a saved game. Replaces capital, bankruptcy
     * flag, and transaction history in one atomic step. Listeners are NOT
     * notified — the restore happens before UI listeners are attached.
     */
    public void restoreState(long capital, boolean bankrupt, List<Transaction> transactions) {
        this.capital = capital;
        this.bankrupt = bankrupt;
        this.transactions.clear();
        this.transactions.addAll(transactions);
    }

    public List<Transaction> getTransactions() {
        return Collections.unmodifiableList(transactions);
    }

    /**
     * Returns total income across all transactions.
     */
    public long getTotalIncome() {
        return transactions.stream()
            .filter(Transaction::isIncome)
            .mapToLong(Transaction::getAmount)
            .sum();
    }

    /**
     * Returns total expenses across all transactions.
     */
    public long getTotalExpenses() {
        return transactions.stream()
            .filter(t -> !t.isIncome())
            .mapToLong(Transaction::getAmount)
            .sum();
    }

    private void notifyCapitalChanged() {
        for (EconomyListener listener : listeners) {
            listener.onCapitalChanged(capital);
        }
    }

    private void notifyBankruptcy() {
        for (EconomyListener listener : listeners) {
            listener.onBankruptcy();
        }
    }
}