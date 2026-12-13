package com.edunexus.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.edunexus.config.DatabaseInitializer;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JTable;
import javax.swing.JButton;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EntityPanelTableTest {
    @TempDir
    Path temporaryDirectory;

    @BeforeEach
    void initializeDatabase() {
        System.setProperty("db.url", "jdbc:sqlite:" + temporaryDirectory.resolve("ui-test.db"));
        System.setProperty("db.legacy.h2.url",
                "jdbc:h2:file:" + temporaryDirectory.resolve("no-legacy") + ";IFEXISTS=TRUE");
        DatabaseInitializer.initialize();
    }

    @AfterEach
    void clearOverrides() {
        System.clearProperty("db.url");
        System.clearProperty("db.legacy.h2.url");
    }

    @Test
    void managementTableSearchFiltersAndSortingOrdersRows() throws Exception {
        AtomicReference<EntityPanel> panelReference = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panelReference.set(new EntityPanel(
                new EntityPanel.Page("Students", "Student", "Test table.", "students",
                        "SELECT id AS ID, full_name AS Name FROM students ORDER BY full_name",
                        EntityPanel.Field.text("full_name", "Name", true)),
                () -> { })));

        EntityPanel panel = panelReference.get();
        JTable table = find(panel, JTable.class);
        JTextField search = find(panel, JTextField.class);
        assertNotNull(table.getRowSorter());
        assertEquals(6, table.getRowCount());

        SwingUtilities.invokeAndWait(() -> search.setText("Sample Student 02"));
        assertEquals(1, table.getRowCount());

        SwingUtilities.invokeAndWait(() -> {
            search.setText("");
            table.getRowSorter().toggleSortOrder(1);
            table.getRowSorter().toggleSortOrder(1);
        });
        assertEquals("Sample Student 06", table.getValueAt(0, 1));
    }

    @Test
    void readOnlyRolePageDoesNotExposeMutationActions() throws Exception {
        AtomicReference<EntityPanel> panelReference = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panelReference.set(new EntityPanel(
                new EntityPanel.Page("My profile", "Student", "Private profile.", "students",
                        "SELECT id AS ID, full_name AS Name FROM students WHERE id = 1",
                        EntityPanel.Access.readOnly(false),
                        EntityPanel.Field.text("full_name", "Name", true)),
                () -> { })));

        java.util.List<String> buttonLabels = new java.util.ArrayList<>();
        collectButtonLabels(panelReference.get(), buttonLabels);
        assertFalse(buttonLabels.contains("Add"));
        assertFalse(buttonLabels.contains("Edit selected"));
        assertFalse(buttonLabels.contains("Delete selected"));
    }

    private static void collectButtonLabels(Component root, java.util.List<String> labels) {
        if (root instanceof JButton button) {
            labels.add(button.getText());
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                collectButtonLabels(child, labels);
            }
        }
    }

    private static <T extends Component> T find(Component root, Class<T> type) {
        if (type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = find(child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
