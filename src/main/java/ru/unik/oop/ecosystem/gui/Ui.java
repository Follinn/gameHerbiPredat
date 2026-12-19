package ru.unik.oop.ecosystem.gui;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Оформление окна и общие элементы управления. */
final class Ui {
    static final Color PAPER = new Color(0xf4f5ef);
    static final Color INK = new Color(0x1d352c);
    static final Color MUTED = new Color(0x576a61);
    static final Color LINE = new Color(0xdce3da);
    static final Color GREEN = new Color(0x196346);

    private Ui() {}

    static Font font(int size, boolean bold) {
        return new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size);
    }

    static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(font(size, bold));
        return label;
    }

    static ImageIcon icon(BufferedImage image, int size) {
        return new ImageIcon(image.getScaledInstance(size, size, Image.SCALE_REPLICATE));
    }

    static JPanel panel(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JPanel card(LayoutManager layout) {
        JPanel card = new JPanel(layout) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
                g.setColor(LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 24, 24);
                g.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(15, 20, 15, 20));
        return card;
    }

    static JButton button(String text, boolean primary, Runnable action) {
        JButton button = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = primary ? GREEN : Color.WHITE;
                if (!isEnabled()) {
                    fill = PAPER;
                } else if (getModel().isPressed()) {
                    fill = primary ? GREEN.darker() : LINE;
                } else if (getModel().isRollover()) {
                    fill = primary ? new Color(0x237957) : new Color(0xeff5ef);
                }
                g.setColor(fill);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g.setColor(isFocusOwner() ? new Color(0x69ac88) : primary && isEnabled() ? fill : LINE);
                g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(11, 16, 11, 16));
        button.setFont(font(14, true));
        button.setForeground(primary ? Color.WHITE : INK);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(event -> action.run());
        return button;
    }

    static JPanel row(String name, JComponent value) {
        JPanel row = panel(new BorderLayout(8, 0));
        JLabel label = label(name, 15, false);
        label.setLabelFor(value);
        label.setForeground(MUTED);
        row.add(label, BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }
}
