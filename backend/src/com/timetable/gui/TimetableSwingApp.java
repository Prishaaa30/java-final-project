package com.timetable.gui;

import com.timetable.TimetableApplication;
import com.timetable.dsa.ScheduleAlgorithms;
import com.timetable.model.Conflict;
import com.timetable.model.TimetableEntry;
import com.timetable.repository.RepositoryFactory;
import com.timetable.repository.TimetableDataStore;
import com.timetable.service.TimetableService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Java AWT/Swing desktop GUI for the Timetable Conflict Detector.
 * Uses {@link BorderLayout}, {@link GridBagLayout}, {@link FlowLayout}, {@link JFrame},
 * {@link JTabbedPane}, {@link JTable}, and {@link TimetableService} over JDBC.
 */
public class TimetableSwingApp extends JFrame {

    private static final String[] DAYS = {
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    };
    private static final String[] COURSE_TYPES = {
            "LECTURE", "LAB", "TUTORIAL", "SEMINAR"
    };

    private final TimetableService service;
    private final JLabel statusBar = new JLabel("Ready");

    // Timetable form controls
    private final JTextField teacherField = new JTextField(16);
    private final JTextField subjectField = new JTextField(16);
    private final JComboBox<String> dayCombo = new JComboBox<>(DAYS);
    private final JComboBox<String> typeCombo = new JComboBox<>(COURSE_TYPES);
    private final JTextField startField = new JTextField("09:00", 8);
    private final JTextField endField = new JTextField("10:00", 8);
    private final JTextField roomField = new JTextField(12);
    private final JTextField sectionField = new JTextField(12);
    private final JTextField notesField = new JTextField(20);
    private Long editingId = null;
    private final JButton saveBtn = new JButton("Add Entry");

    // Search & Sort controls (DSA)
    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> sortCombo = new JComboBox<>(new String[]{
            "schedule", "subject", "teacher", "room", "section", "id"
    });
    private final JComboBox<String> orderCombo = new JComboBox<>(new String[]{"asc", "desc"});

    private final DefaultTableModel entriesModel = new DefaultTableModel(
            new String[]{"ID", "Subject", "Type", "Teacher", "Day", "Start", "End", "Room", "Section"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable entriesTable = new JTable(entriesModel);

    private final DefaultTableModel conflictsModel = new DefaultTableModel(
            new String[]{"Key", "Type", "Severity", "Overlap (min)", "Status", "Description"}, 0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable conflictsTable = new JTable(conflictsModel);
    private final JTextArea dbInfoArea = new JTextArea(16, 60);

    public TimetableSwingApp(TimetableService service) {
        super("Timetable Conflict Detector - Java AWT/Swing GUI");
        this.service = service;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1060, 680));
        setLayout(new BorderLayout(8, 8));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildTabs(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);
        refreshAll();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(79, 70, 229));
        header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel title = new JLabel("Timetable Conflict Detector (Core Java + OOP + DSA + JDBC)");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SansSerif", Font.BOLD, 17));

        JButton refreshBtn = new JButton("Refresh Data");
        refreshBtn.addActionListener(e -> refreshAll());

        header.add(title, BorderLayout.WEST);
        header.add(refreshBtn, BorderLayout.EAST);
        return header;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Timetable Manager", buildManagerTab());
        tabs.addTab("Conflict Detection", buildConflictsTab());
        tabs.addTab("JDBC & DSA Diagnostics", buildDiagnosticsTab());
        return tabs;
    }

    private JPanel buildManagerTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Form panel using AWT GridBagLayout
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Add / Edit Class Schedule"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addFormField(formPanel, gbc, 0, 0, "Teacher:", teacherField);
        addFormField(formPanel, gbc, 2, 0, "Subject:", subjectField);
        addFormField(formPanel, gbc, 4, 0, "Day:", dayCombo);

        addFormField(formPanel, gbc, 0, 1, "Start (HH:mm):", startField);
        addFormField(formPanel, gbc, 2, 1, "End (HH:mm):", endField);
        addFormField(formPanel, gbc, 4, 1, "Type:", typeCombo);

        addFormField(formPanel, gbc, 0, 2, "Room / Lab:", roomField);
        addFormField(formPanel, gbc, 2, 2, "Section:", sectionField);
        addFormField(formPanel, gbc, 4, 2, "Notes:", notesField);

        JPanel formButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        JButton clearBtn = new JButton("Clear Form");
        JButton deleteBtn = new JButton("Delete Selected");
        JButton seedBtn = new JButton("Seed Sample Data");

        saveBtn.addActionListener(e -> saveEntry());
        clearBtn.addActionListener(e -> resetForm());
        deleteBtn.addActionListener(e -> deleteSelectedEntry());
        seedBtn.addActionListener(e -> {
            service.seedSampleData();
            refreshAll();
            statusBar.setText("Seeded sample timetable entries into database.");
        });

        formButtons.add(seedBtn);
        formButtons.add(clearBtn);
        formButtons.add(deleteBtn);
        formButtons.add(saveBtn);

        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 6;
        formPanel.add(formButtons, gbc);

        // Search & Sort toolbar using AWT FlowLayout
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        toolbar.setBorder(BorderFactory.createTitledBorder("DSA Search & Merge Sort"));
        toolbar.add(new JLabel("Search:"));
        toolbar.add(searchField);
        toolbar.add(new JLabel("Sort By:"));
        toolbar.add(sortCombo);
        toolbar.add(new JLabel("Order:"));
        toolbar.add(orderCombo);
        JButton applySearchBtn = new JButton("Apply Search & Sort");
        JButton binaryLookupBtn = new JButton("Binary Search ID");
        applySearchBtn.addActionListener(e -> refreshEntriesTable());
        binaryLookupBtn.addActionListener(e -> lookupById());
        toolbar.add(applySearchBtn);
        toolbar.add(binaryLookupBtn);

        entriesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        entriesTable.setRowHeight(24);
        entriesTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = entriesTable.getSelectedRow();
                if (row >= 0) {
                    loadRowIntoForm(row);
                }
            }
        });

        JPanel topStack = new JPanel(new BorderLayout(6, 6));
        topStack.add(formPanel, BorderLayout.NORTH);
        topStack.add(toolbar, BorderLayout.SOUTH);

        panel.add(topStack, BorderLayout.NORTH);
        panel.add(new JScrollPane(entriesTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildConflictsTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton scanBtn = new JButton("Scan Conflicts (Polymorphic Rules + QuickSort)");
        JButton resolveBtn = new JButton("Mark Selected Resolved");
        JButton reopenBtn = new JButton("Mark Unresolved");

        scanBtn.addActionListener(e -> refreshConflictsTable());
        resolveBtn.addActionListener(e -> toggleConflictStatus("RESOLVED"));
        reopenBtn.addActionListener(e -> toggleConflictStatus("UNRESOLVED"));

        actions.add(scanBtn);
        actions.add(resolveBtn);
        actions.add(reopenBtn);

        conflictsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        conflictsTable.setRowHeight(24);

        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(conflictsTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildDiagnosticsTab() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        dbInfoArea.setEditable(false);
        dbInfoArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        panel.add(new JScrollPane(dbInfoArea), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));
        footer.add(statusBar, BorderLayout.WEST);
        return footer;
    }

    private static void addFormField(
            JPanel panel,
            GridBagConstraints gbc,
            int x,
            int y,
            String label,
            java.awt.Component comp
    ) {
        gbc.gridx = x;
        gbc.gridy = y;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = x + 1;
        gbc.weightx = 1.0;
        panel.add(comp, gbc);
    }

    private void saveEntry() {
        try {
            TimetableEntry entry = new TimetableEntry(
                    editingId != null ? editingId : 0L,
                    teacherField.getText(),
                    subjectField.getText(),
                    (String) dayCombo.getSelectedItem(),
                    startField.getText(),
                    endField.getText(),
                    roomField.getText(),
                    sectionField.getText(),
                    (String) typeCombo.getSelectedItem(),
                    notesField.getText(),
                    null,
                    null
            );
            if (editingId == null) {
                service.addTimetable(entry);
                statusBar.setText("Added entry: " + entry.getSummary());
            } else {
                service.updateTimetable(editingId, entry);
                statusBar.setText("Updated entry #" + editingId);
            }
            resetForm();
            refreshAll();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteSelectedEntry() {
        int row = entriesTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a row to delete.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        long id = Long.parseLong(String.valueOf(entriesModel.getValueAt(row, 0)));
        service.deleteTimetable(id);
        resetForm();
        refreshAll();
        statusBar.setText("Deleted entry #" + id);
    }

    private void lookupById() {
        String raw = JOptionPane.showInputDialog(this, "Enter Timetable ID for Binary Search:");
        if (raw == null || raw.isBlank()) return;
        try {
            long id = Long.parseLong(raw.trim());
            TimetableEntry found = service.findByIdBinarySearch(id);
            if (found == null) {
                JOptionPane.showMessageDialog(this, "No entry found with ID #" + id);
            } else {
                JOptionPane.showMessageDialog(this,
                        found.getSummary() + "\nTeacher: " + found.getTeacher(),
                        "Binary Search Hit", JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric ID.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleConflictStatus(String nextStatus) {
        int row = conflictsTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a conflict row first.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String key = String.valueOf(conflictsModel.getValueAt(row, 0));
        service.updateConflictStatus(key, nextStatus, "Updated via Swing GUI");
        refreshAll();
        statusBar.setText("Conflict " + key + " marked " + nextStatus);
    }

    private void loadRowIntoForm(int row) {
        long id = Long.parseLong(String.valueOf(entriesModel.getValueAt(row, 0)));
        TimetableEntry entry = service.findByIdBinarySearch(id);
        if (entry == null) return;
        editingId = entry.getId();
        subjectField.setText(entry.getSubject());
        typeCombo.setSelectedItem(entry.getCourseType());
        teacherField.setText(entry.getTeacher());
        dayCombo.setSelectedItem(entry.getDay());
        startField.setText(entry.getStartTime());
        endField.setText(entry.getEndTime());
        roomField.setText(entry.getRoom());
        sectionField.setText(entry.getSection());
        notesField.setText(entry.getNotes());
        saveBtn.setText("Update #" + editingId);
    }

    private void resetForm() {
        editingId = null;
        teacherField.setText("");
        subjectField.setText("");
        dayCombo.setSelectedIndex(0);
        typeCombo.setSelectedIndex(0);
        startField.setText("09:00");
        endField.setText("10:00");
        roomField.setText("");
        sectionField.setText("");
        notesField.setText("");
        saveBtn.setText("Add Entry");
    }

    private void refreshAll() {
        refreshEntriesTable();
        refreshConflictsTable();
        refreshDiagnostics();
    }

    private void refreshEntriesTable() {
        entriesModel.setRowCount(0);
        List<TimetableEntry> list = service.searchAndSort(
                searchField.getText(),
                (String) sortCombo.getSelectedItem(),
                (String) orderCombo.getSelectedItem()
        );
        for (TimetableEntry e : list) {
            entriesModel.addRow(new Object[]{
                    e.getId(), e.getSubject(), e.getCourseType(), e.getTeacher(),
                    e.getDay(), e.getStartTime(), e.getEndTime(), e.getRoom(), e.getSection()
            });
        }
        statusBar.setText("Loaded " + list.size() + " entries.");
    }

    private void refreshConflictsTable() {
        conflictsModel.setRowCount(0);
        List<Conflict> conflicts = service.findConflicts();
        for (Conflict c : conflicts) {
            conflictsModel.addRow(new Object[]{
                    c.getKey(), c.getType(), c.getSeverity(),
                    c.getOverlapMinutes(), c.getStatus(), c.getDescription()
            });
        }
    }

    private void refreshDiagnostics() {
        Map<String, Object> db = service.getDatabaseInfo();
        List<TimetableEntry> all = service.getAllTimetables();
        Map<String, Integer> dayCounts = ScheduleAlgorithms.countFrequencies(all, "day");

        StringBuilder sb = new StringBuilder();
        sb.append("=== JDBC DATABASE CONNECTION ===\n");
        for (Map.Entry<String, Object> entry : db.entrySet()) {
            sb.append(String.format("%-22s: %s%n", entry.getKey(), entry.getValue()));
        }
        sb.append("\n=== DSA SUMMARY (ArrayList, HashMap, Merge Sort, Quick Sort, Binary Search) ===\n");
        sb.append("HashMap ID Index Size : ").append(ScheduleAlgorithms.buildIdIndex(all).size()).append('\n');
        sb.append("Day Distribution      : ").append(dayCounts).append('\n');
        sb.append("Total Conflicts       : ").append(service.findConflicts().size()).append('\n');
        dbInfoArea.setText(sb.toString());
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        Path dataDir = TimetableApplication.resolveDataDir();
        TimetableDataStore repository = RepositoryFactory.create(dataDir);
        TimetableService service = new TimetableService(repository);
        SwingUtilities.invokeLater(() -> new TimetableSwingApp(service).setVisible(true));
    }
}
