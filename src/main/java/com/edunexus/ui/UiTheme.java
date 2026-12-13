package com.edunexus.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class UiTheme {
    private UiTheme() {
    }

    public static void setup(boolean dark) {
        if (dark) {
            FlatDarkLaf.setup();
            UIManager.put("Panel.background", new java.awt.Color(0x16, 0x1B, 0x2B));
            UIManager.put("Table.background", new java.awt.Color(0x1D, 0x24, 0x37));
            UIManager.put("Table.alternateRowColor", new java.awt.Color(0x22, 0x2B, 0x40));
        } else {
            FlatLightLaf.setup();
            UIManager.put("Panel.background", new java.awt.Color(0xF5, 0xF7, 0xFB));
            UIManager.put("Table.background", java.awt.Color.WHITE);
            UIManager.put("Table.alternateRowColor", new java.awt.Color(0xF7, 0xF9, 0xFC));
        }
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.rowHeight", 38);
    }

    public static void refresh(Window window) {
        SwingUtilities.updateComponentTreeUI(window);
        refreshColors(window);
    }

    private static void refreshColors(Component component) {
        if (component instanceof JComponent swingComponent
                && Boolean.TRUE.equals(swingComponent.getClientProperty("EduNexus.surface"))) {
            swingComponent.setBackground(UIManager.getColor("Panel.background"));
        }
        if (component instanceof JTable table) {
            table.setBackground(UIManager.getColor("Table.background"));
            table.setSelectionBackground(UIManager.getColor("Table.selectionBackground"));
            table.setSelectionForeground(UIManager.getColor("Table.selectionForeground"));
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                refreshColors(child);
            }
        }
    }
}
