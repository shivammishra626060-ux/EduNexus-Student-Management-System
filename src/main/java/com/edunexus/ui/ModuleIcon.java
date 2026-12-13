package com.edunexus.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

final class ModuleIcon implements Icon {
    private final String kind;
    private final Color color;

    ModuleIcon(String kind, Color color) {
        this.kind = kind;
        this.color = color;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (kind) {
            case "dashboard" -> {
                g.drawRoundRect(2, 2, 7, 7, 2, 2);
                g.drawRoundRect(12, 2, 7, 7, 2, 2);
                g.drawRoundRect(2, 12, 7, 7, 2, 2);
                g.drawRoundRect(12, 12, 7, 7, 2, 2);
            }
            case "students", "teachers", "profile", "users" -> {
                g.drawOval(7, 2, 7, 7);
                g.drawArc(3, 10, 15, 11, 0, 180);
                if ("users".equals(kind)) {
                    g.drawArc(0, 9, 8, 8, 0, 180);
                    g.drawArc(13, 9, 8, 8, 0, 180);
                }
            }
            case "courses" -> {
                g.drawRoundRect(2, 3, 8, 16, 2, 2);
                g.drawRoundRect(10, 3, 9, 16, 2, 2);
                g.drawLine(10, 4, 10, 18);
            }
            case "attendance" -> {
                g.drawOval(2, 2, 17, 17);
                g.drawLine(6, 10, 9, 13);
                g.drawLine(9, 13, 15, 7);
            }
            case "exams" -> {
                g.drawRoundRect(3, 4, 15, 15, 2, 2);
                g.drawLine(3, 8, 18, 8);
                g.drawLine(7, 2, 7, 6);
                g.drawLine(14, 2, 14, 6);
                g.drawLine(7, 12, 9, 12);
                g.drawLine(12, 12, 14, 12);
            }
            case "results" -> {
                g.drawLine(3, 18, 3, 3);
                g.drawLine(3, 18, 19, 18);
                g.drawLine(6, 14, 10, 10);
                g.drawLine(10, 10, 13, 12);
                g.drawLine(13, 12, 18, 6);
            }
            case "fees", "payments" -> {
                g.drawRoundRect(2, 4, 17, 13, 2, 2);
                g.drawLine(3, 8, 18, 8);
                if ("payments".equals(kind)) {
                    g.drawLine(6, 13, 10, 13);
                } else {
                    g.drawOval(8, 10, 5, 5);
                }
            }
            default -> {
                g.drawRoundRect(3, 3, 15, 15, 3, 3);
                g.drawLine(6, 10, 15, 10);
            }
        }
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return 22;
    }

    @Override
    public int getIconHeight() {
        return 22;
    }
}
