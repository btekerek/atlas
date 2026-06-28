package com.atlas.model.economy;

/**
 * Listener for economy state changes that affect UI and game flow.
 */
public interface EconomyListener {

    /**
     * Called whenever capital changes.
     */
    void onCapitalChanged(long newCapital);

    /**
     * Called when the player becomes bankrupt.
     */
    void onBankruptcy();
}