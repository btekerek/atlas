package com.atlas;

import com.atlas.view.MainMenuScreen;
import javax.swing.SwingUtilities;

/**
 * Application entry point.
 * Launches the main menu on the Swing Event Dispatch Thread.
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(MainMenuScreen::new);
    }
}