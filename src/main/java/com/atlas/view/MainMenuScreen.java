package com.atlas.view;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

/**
 * The main menu screen shown on application launch.
 * Provides New Game, Load Game, and Exit options.
 */
public class MainMenuScreen extends JFrame {

    public MainMenuScreen() {
        setTitle("ATLAS");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(30, 40, 55));

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(new Color(30, 40, 55));
        panel.add(Box.createVerticalGlue());

        JLabel title = new JLabel("ATLAS");
        title.setFont(new Font("Arial", Font.BOLD, 64));
        title.setForeground(new Color(240, 200, 80));
        title.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(title);

        panel.add(Box.createRigidArea(new Dimension(0, 50)));

        JButton newGame = createButton("New Game");
        JButton loadGame = createButton("Load Game");
        JButton exit = createButton("Exit");

        for (JButton btn : new JButton[]{newGame, loadGame, exit}) {
            panel.add(btn);
            panel.add(Box.createRigidArea(new Dimension(0, 14)));
        }

        panel.add(Box.createVerticalGlue());

        newGame.addActionListener(e -> {
            new GameScreen();
            dispose();
        });

        loadGame.addActionListener(e -> {
            new LoadGameScreen();
            dispose();
        });

        exit.addActionListener(e -> System.exit(0));

        add(panel);
        setVisible(true);
    }

    private JButton createButton(String text) {
        JButton btn = new JButton(text);
        btn.setAlignmentX(CENTER_ALIGNMENT);
        btn.setMaximumSize(new Dimension(220, 48));
        btn.setFont(new Font("Arial", Font.BOLD, 16));
        btn.setBackground(new Color(50, 120, 180));
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        return btn;
    }
}