package com.atlas.view;

import com.atlas.persistence.SaveData;
import com.atlas.persistence.SaveManager;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lists every save in the default saves directory and lets the player
 * load or delete one.
 *
 * Can be opened either from the main menu or from an active game.
 */
public class LoadGameScreen extends JFrame {

    private static final Color BG         = new Color(30, 40, 55);
    private static final Color PANEL_BG   = new Color(40, 50, 65);
    private static final Color ACCENT     = new Color(240, 200, 80);
    private static final Color ROW_ALT    = new Color(50, 62, 80);
    private static final Color BTN_BG     = new Color(50, 120, 180);
    private static final Color DANGER_BG  = new Color(180, 70, 70);
    private static final Color MUTED      = new Color(180, 190, 200);

    private final SaveManager saveManager;
    private final DefaultListModel<SaveManager.SaveInfo> listModel = new DefaultListModel<>();
    private final JList<SaveManager.SaveInfo> saveList = new JList<>(listModel);
    private final JButton loadBtn;
    private final JButton deleteBtn;
    private final Runnable onBackAction;
    private final Consumer<SaveData> onLoadAction;

    private boolean backHandled = false;

    public LoadGameScreen() {
        this(
                () -> SwingUtilities.invokeLater(MainMenuScreen::new),
                data -> SwingUtilities.invokeLater(() -> new GameScreen(data))
        );
    }

    public LoadGameScreen(Runnable onBackAction, Consumer<SaveData> onLoadAction) {
        this.saveManager = new SaveManager();
        this.onBackAction = onBackAction != null
                ? onBackAction
                : () -> SwingUtilities.invokeLater(MainMenuScreen::new);
        this.onLoadAction = onLoadAction != null
                ? onLoadAction
                : data -> SwingUtilities.invokeLater(() -> new GameScreen(data));

        setTitle("Atlas — Load Game");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(720, 520);
        setMinimumSize(new Dimension(560, 400));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(0, 0));

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                back();
            }
        });

        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 12));
        header.setBackground(BG);
        JLabel title = new JLabel("Load Game");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(ACCENT);
        header.add(title);
        add(header, BorderLayout.NORTH);

        saveList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        saveList.setBackground(PANEL_BG);
        saveList.setForeground(Color.WHITE);
        saveList.setFixedCellHeight(56);
        saveList.setCellRenderer(new SaveRowRenderer());

        JScrollPane scroll = new JScrollPane(saveList);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(PANEL_BG);
        scroll.setBackground(PANEL_BG);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        footer.setBackground(BG);
        loadBtn = styledButton("Load", BTN_BG);
        deleteBtn = styledButton("Delete", DANGER_BG);
        JButton backBtn = styledButton("Back", new Color(90, 100, 120));

        loadBtn.addActionListener(e -> loadSelected());
        deleteBtn.addActionListener(e -> deleteSelected());
        backBtn.addActionListener(e -> back());

        footer.add(backBtn);
        footer.add(deleteBtn);
        footer.add(loadBtn);
        add(footer, BorderLayout.SOUTH);

        saveList.addListSelectionListener(e -> updateButtonState());

        saveList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2 && javax.swing.SwingUtilities.isLeftMouseButton(e)) {
                    int idx = saveList.locationToIndex(e.getPoint());
                    if (idx >= 0 && saveList.getCellBounds(idx, idx).contains(e.getPoint())) {
                        saveList.setSelectedIndex(idx);
                        loadSelected();
                    }
                }
            }
        });

        refreshList();
        setVisible(true);
    }

    private void refreshList() {
        listModel.clear();
        List<SaveManager.SaveInfo> saves = saveManager.listSaves();
        for (SaveManager.SaveInfo info : saves) {
            listModel.addElement(info);
        }
        if (!saves.isEmpty()) {
            saveList.setSelectedIndex(0);
        }
        updateButtonState();
    }

    private void updateButtonState() {
        boolean hasSelection = saveList.getSelectedValue() != null;
        loadBtn.setEnabled(hasSelection);
        deleteBtn.setEnabled(hasSelection);
    }

    private void loadSelected() {
        SaveManager.SaveInfo info = saveList.getSelectedValue();
        if (info == null) return;

        SaveData data;
        try {
            data = saveManager.load(info.path());
        } catch (Exception ex) {
            ModernDialog.showChoice(this,
                    "Load Failed",
                    "Could not read save: " + ex.getMessage(),
                    ModernDialog.Level.ERROR,
                    new String[] { "OK" },
                    0);
            return;
        }

        backHandled = true;
        dispose();
        onLoadAction.accept(data);
    }

    private void deleteSelected() {
        SaveManager.SaveInfo info = saveList.getSelectedValue();
        if (info == null) return;

        int choice = ModernDialog.showChoice(this,
                "Delete Save",
                "Delete save '" + info.name() + "'? This cannot be undone.",
                ModernDialog.Level.WARNING,
                new String[] { "Cancel", "Delete" },
                1);

        if (choice != 1) return;

        try {
            saveManager.delete(info.path());
        } catch (Exception ex) {
            ModernDialog.showChoice(this,
                    "Delete Failed",
                    ex.getMessage(),
                    ModernDialog.Level.ERROR,
                    new String[] { "OK" },
                    0);
            return;
        }
        refreshList();
    }

    private void back() {
        if (backHandled) return;
        backHandled = true;
        dispose();
        onBackAction.run();
    }

    private JButton styledButton(String text, Color bg) {
        JButton b = new JButton(text);
        b.setFont(new Font("Arial", Font.BOLD, 14));
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setPreferredSize(new Dimension(110, 36));
        return b;
    }

    private static class SaveRowRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {

            SaveManager.SaveInfo info = (SaveManager.SaveInfo) value;

            JPanel row = new JPanel();
            row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));
            row.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 16, 8, 16));

            JLabel name = new JLabel(info.name());
            name.setFont(new Font("Arial", Font.BOLD, 14));

            String meta = String.format("%s  •  €%,d  •  %d vehicle%s  •  %d route%s",
                    info.displayTimestamp(),
                    info.capital(),
                    info.vehicleCount(), info.vehicleCount() == 1 ? "" : "s",
                    info.routeCount(),   info.routeCount()   == 1 ? "" : "s");
            JLabel metaLabel = new JLabel(meta);
            metaLabel.setFont(new Font("Arial", Font.PLAIN, 12));

            row.add(name);
            row.add(Box.createRigidArea(new Dimension(0, 2)));
            row.add(metaLabel);

            if (isSelected) {
                row.setBackground(ACCENT);
                name.setForeground(Color.BLACK);
                metaLabel.setForeground(new Color(60, 60, 60));
            } else {
                row.setBackground(index % 2 == 0 ? PANEL_BG : ROW_ALT);
                name.setForeground(Color.WHITE);
                metaLabel.setForeground(MUTED);
            }
            return row;
        }
    }
}