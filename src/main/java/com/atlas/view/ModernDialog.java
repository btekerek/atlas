package com.atlas.view;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Dark-themed modal dialog replacing the default JOptionPane look.
 * <p>
 * Every dialog has:
 * <ul>
 *   <li>A dark rounded background that matches the main game UI</li>
 *   <li>A coloured title bar (blue / orange / red depending on severity)</li>
 *   <li>Flat buttons with a hover highlight</li>
 * </ul>
 * Buttons respond to Esc (first option) and Enter (last option) as a mild
 * keyboard convenience.
 */
public final class ModernDialog {

    public enum Level { INFO, WARNING, ERROR, GAME_OVER }

    private static final Color BG          = new Color(32, 42, 58);
    private static final Color PANEL_BG    = new Color(42, 54, 72);
    private static final Color TEXT        = new Color(230, 235, 245);
    private static final Color TEXT_MUTED  = new Color(180, 195, 210);
    private static final Color BTN_IDLE    = new Color(60, 85, 115);
    private static final Color BTN_HOVER   = new Color(85, 120, 165);
    private static final Color BTN_PRIMARY = new Color(245, 180, 60);
    private static final Color BTN_PRIMARY_HOVER = new Color(255, 200, 90);
    private static final Color BTN_PRIMARY_TEXT  = new Color(30, 30, 30);

    private ModernDialog() { }

    public static void showMessage(Component parent, String title, String message, Level level) {
        showChoice(parent, title, message, level, new String[] { "OK" }, 0);
    }

    /**
     * Shows a modal dialog with one or more buttons. Returns the index of the
     * chosen option, or -1 if the dialog was closed without a selection.
     *
     * @param primaryIndex index of the option that gets the accent colour,
     *                     or -1 for none.
     */
    public static int showChoice(Component parent, String title, String message,
                                 Level level, String[] options, int primaryIndex) {
        Window owner = parent instanceof Window ? (Window) parent
                : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setUndecorated(true);
        dialog.setResizable(false);

        final int[] result = { -1 };

        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(BG);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.setColor(accentColor(level));
                g2.fillRoundRect(0, 0, getWidth(), 6, 14, 14);
                g2.fillRect(0, 3, getWidth(), 3);
                g2.setColor(new Color(255, 255, 255, 22));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.dispose();
            }
        };
        root.setOpaque(false);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));

        // Title
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        titleLabel.setForeground(accentColor(level));
        titleLabel.setBorder(BorderFactory.createEmptyBorder(6, 0, 10, 0));
        root.add(titleLabel, BorderLayout.NORTH);

        // Message — wraps naturally when given <html>
        String html = "<html><body style='width:320px; color:rgb("
                + TEXT.getRed() + "," + TEXT.getGreen() + "," + TEXT.getBlue()
                + ");'>" + escapeHtml(message).replace("\n", "<br>") + "</body></html>";
        JLabel messageLabel = new JLabel(html);
        messageLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        messageLabel.setForeground(TEXT);
        JPanel messagePanel = new JPanel(new BorderLayout());
        messagePanel.setOpaque(false);
        messagePanel.setBorder(BorderFactory.createEmptyBorder(2, 2, 14, 2));
        messagePanel.add(messageLabel, BorderLayout.CENTER);
        root.add(messagePanel, BorderLayout.CENTER);

        // Button row — right-aligned
        JPanel buttonRow = new JPanel();
        buttonRow.setOpaque(false);
        buttonRow.setLayout(new BoxLayout(buttonRow, BoxLayout.X_AXIS));
        buttonRow.add(Box.createHorizontalGlue());

        JButton[] btns = new JButton[options.length];
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            boolean isPrimary = (i == primaryIndex);
            JButton btn = makeButton(options[i], isPrimary);
            btn.addActionListener(e -> {
                result[0] = idx;
                dialog.dispose();
            });
            btns[i] = btn;
            if (i > 0) buttonRow.add(Box.createRigidArea(new Dimension(8, 0)));
            buttonRow.add(btn);
        }
        root.add(buttonRow, BorderLayout.SOUTH);

        // Esc = cancel (first option); Enter = confirm (primary or last option).
        int enterIndex = primaryIndex >= 0 ? primaryIndex : options.length - 1;
        root.getInputMap(JPanel.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        root.getActionMap().put("cancel", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                result[0] = 0;
                dialog.dispose();
            }
        });
        root.getInputMap(JPanel.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "confirm");
        root.getActionMap().put("confirm", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                result[0] = enterIndex;
                dialog.dispose();
            }
        });

        // Panel wrapper so the root paint (rounded background) is visible.
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(PANEL_BG);
        wrapper.setOpaque(false);
        wrapper.add(root, BorderLayout.CENTER);

        dialog.setContentPane(wrapper);
        dialog.setBackground(new Color(0, 0, 0, 0));
        dialog.getRootPane().setOpaque(false);
        dialog.getContentPane().setBackground(new Color(0, 0, 0, 0));

        dialog.pack();
        Dimension size = dialog.getSize();
        size.width = Math.max(size.width, 380);
        dialog.setSize(size);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return result[0];
    }

    private static JButton makeButton(String label, boolean primary) {
        final Color idle = primary ? BTN_PRIMARY : BTN_IDLE;
        final Color hover = primary ? BTN_PRIMARY_HOVER : BTN_HOVER;
        final Color fg = primary ? BTN_PRIMARY_TEXT : TEXT;
        JButton btn = new JButton(label) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setBackground(idle);
        btn.setForeground(fg);
        btn.setFont(new Font("Segoe UI", primary ? Font.BOLD : Font.PLAIN, 13));
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setOpaque(false);
        btn.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 18));
        btn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { btn.setBackground(hover); btn.repaint(); }
            @Override public void mouseExited(MouseEvent e)  { btn.setBackground(idle);  btn.repaint(); }
        });
        return btn;
    }

    private static Color accentColor(Level level) {
        return switch (level) {
            case INFO      -> new Color(90, 170, 230);
            case WARNING   -> new Color(245, 175, 70);
            case ERROR     -> new Color(230, 95, 95);
            case GAME_OVER -> new Color(230, 95, 95);
        };
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
