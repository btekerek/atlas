package com.atlas.view;

import com.atlas.persistence.SaveData;
import com.atlas.persistence.SaveManager;

import javax.swing.BorderFactory;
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
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dedicated Save Game UI.
 * Lets the player type a save name, inspect existing saves,
 * overwrite intentionally, or delete an old save.
 */
public class SaveGameScreen extends JFrame {

    private static final Color BG         = new Color(30, 40, 55);
    private static final Color PANEL_BG   = new Color(40, 50, 65);
    private static final Color ACCENT     = new Color(240, 200, 80);
    private static final Color ROW_ALT    = new Color(50, 62, 80);
    private static final Color BTN_BG     = new Color(50, 120, 180);
    private static final Color DANGER_BG  = new Color(180, 70, 70);
    private static final Color MUTED      = new Color(180, 190, 200);

    private final SaveManager saveManager = new SaveManager();
    private final SaveData snapshot;
    private final Consumer<String> onSaved;

    private final DefaultListModel<SaveManager.SaveInfo> listModel = new DefaultListModel<>();
    private final JList<SaveManager.SaveInfo> saveList = new JList<>(listModel);
    private final JTextField nameField = new JTextField();

    public SaveGameScreen(JFrame owner, SaveData snapshot, Consumer<String> onSaved) {
        this.snapshot = snapshot;
        this.onSaved = onSaved;

        setTitle("Atlas — Save Game");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(760, 560);
        setMinimumSize(new Dimension(580, 420));
        setLocationRelativeTo(owner);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(0, 0));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BG);
        header.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));

        JLabel title = new JLabel("Save Game");
        title.setFont(new Font("Arial", Font.BOLD, 28));
        title.setForeground(ACCENT);
        header.add(title, BorderLayout.WEST);

        add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setBackground(BG);
        center.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));

        JPanel namePanel = new JPanel();
        namePanel.setLayout(new BoxLayout(namePanel, BoxLayout.Y_AXIS));
        namePanel.setBackground(BG);

        JLabel fieldLabel = new JLabel("Save name");
        fieldLabel.setForeground(Color.WHITE);
        fieldLabel.setFont(new Font("Arial", Font.BOLD, 13));
        fieldLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        nameField.setPreferredSize(new Dimension(400, 34));
        nameField.setFont(new Font("Arial", Font.PLAIN, 14));
        nameField.setText(SaveManager.timestampedName());
        nameField.addActionListener(e -> saveCurrent());

        JLabel hint = new JLabel("Select an existing save to overwrite it, or type a new name.");
        hint.setForeground(MUTED);
        hint.setFont(new Font("Arial", Font.PLAIN, 12));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);

        namePanel.add(fieldLabel);
        namePanel.add(Box.createRigidArea(new Dimension(0, 6)));
        namePanel.add(nameField);
        namePanel.add(Box.createRigidArea(new Dimension(0, 6)));
        namePanel.add(hint);

        center.add(namePanel, BorderLayout.NORTH);

        saveList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        saveList.setBackground(PANEL_BG);
        saveList.setForeground(Color.WHITE);
        saveList.setFixedCellHeight(56);
        saveList.setCellRenderer(new SaveRowRenderer());
        saveList.addListSelectionListener(e -> {
            SaveManager.SaveInfo selected = saveList.getSelectedValue();
            if (selected != null) {
                nameField.setText(selected.name());
            }
        });

        JScrollPane scroll = new JScrollPane(saveList);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(PANEL_BG);
        scroll.setBackground(PANEL_BG);

        center.add(scroll, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        footer.setBackground(BG);

        JButton deleteBtn = styledButton("Delete", DANGER_BG);
        JButton cancelBtn = styledButton("Cancel", new Color(90, 100, 120));
        JButton saveBtn = styledButton("Save", BTN_BG);

        deleteBtn.addActionListener(e -> deleteSelected());
        cancelBtn.addActionListener(e -> dispose());
        saveBtn.addActionListener(e -> saveCurrent());

        footer.add(cancelBtn);
        footer.add(deleteBtn);
        footer.add(saveBtn);
        add(footer, BorderLayout.SOUTH);

        refreshList();
        setVisible(true);
    }

    private void refreshList() {
        listModel.clear();
        List<SaveManager.SaveInfo> saves = saveManager.listSaves();
        for (SaveManager.SaveInfo info : saves) {
            listModel.addElement(info);
        }
    }

    private void saveCurrent() {
        String name = nameField.getText() == null ? "" : nameField.getText().trim();
        if (name.isBlank()) {
            ModernDialog.showChoice(this,
                    "Missing Name",
                    "Please enter a save name.",
                    ModernDialog.Level.WARNING,
                    new String[] { "OK" },
                    0);
            return;
        }

        try {
            if (Files.exists(saveManager.pathFor(name))) {
                int overwrite = ModernDialog.showChoice(this,
                        "Overwrite Save",
                        "Save '" + name + "' already exists. Overwrite it?",
                        ModernDialog.Level.WARNING,
                        new String[] { "Cancel", "Overwrite" },
                        1);
                if (overwrite != 1) {
                    return;
                }
            }

            saveManager.save(snapshot, name);
            if (onSaved != null) {
                onSaved.accept(name);
            }
            dispose();
        } catch (Exception ex) {
            ModernDialog.showChoice(this,
                    "Save Failed",
                    ex.getMessage(),
                    ModernDialog.Level.ERROR,
                    new String[] { "OK" },
                    0);
        }
    }

    private void deleteSelected() {
        SaveManager.SaveInfo info = saveList.getSelectedValue();
        if (info == null) {
            ModernDialog.showChoice(this,
                    "No Selection",
                    "Select a save to delete.",
                    ModernDialog.Level.WARNING,
                    new String[] { "OK" },
                    0);
            return;
        }

        int choice = ModernDialog.showChoice(this,
                "Delete Save",
                "Delete save '" + info.name() + "'? This cannot be undone.",
                ModernDialog.Level.WARNING,
                new String[] { "Cancel", "Delete" },
                1);

        if (choice != 1) return;

        try {
            saveManager.delete(info.path());
            refreshList();
            nameField.setText(SaveManager.timestampedName());
        } catch (Exception ex) {
            ModernDialog.showChoice(this,
                    "Delete Failed",
                    ex.getMessage(),
                    ModernDialog.Level.ERROR,
                    new String[] { "OK" },
                    0);
        }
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
            row.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));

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