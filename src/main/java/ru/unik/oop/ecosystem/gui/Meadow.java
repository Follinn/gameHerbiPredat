package ru.unik.oop.ecosystem.gui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import ru.unik.oop.ecosystem.model.Creature;
import ru.unik.oop.ecosystem.model.Grid;
import ru.unik.oop.ecosystem.model.Position;
import ru.unik.oop.ecosystem.model.Simulation;
import ru.unik.oop.ecosystem.model.Species;

/** Готовый кадр поля. Окно может перерисовать его, пока модель считает следующий шаг. */
final class Meadow extends JPanel {
    static final BufferedImage RABBIT = sprite(
            "      ##   ##   ",
            "     #ww# #ww#  ",
            "     #wpw#wpw#  ",
            "      #wpwwp#   ",
            "      #wwwww#   ",
            "     #wwwwwww#  ",
            "   ###wwwww#w#  ",
            "  #wwwwwwwwwwb# ",
            " #wwwwwwwwpwww# ",
            "##wwwwwwwwsss#  ",
            "#swwwswwsw##    ",
            " #swwswwsw#     ",
            " #sswww#sww#    ",
            "  ##### ###     ");
    static final BufferedImage FOX = sprite(
            "       #    #   ",
            "      #o#  #o#  ",
            "      #bb##bo#  ",
            "      #oooooo#  ",
            " #   #ooooooo#  ",
            "#w#  #ooooo#wo# ",
            "#ww##ooooowwww#b",
            "#oo#oooooowwww# ",
            " #ooooooooww##  ",
            "  #orooooow#    ",
            "   #rooroo#     ",
            "   #ro##ro#     ",
            "   #bb##bb#     ",
            "    ##  ##      ");
    static final BufferedImage GRASS = sprite(
            "               ",
            "        d      ",
            "       dg   dd ",
            "  d   dgg  dg  ",
            "  dg  dgg dgg  ",
            "  dgg dggdgg   ",
            "   dggggggg  d ",
            "   dgggggg dd  ",
            "    dggggdgg   ",
            "     ddggdd    ",
            "       dd      ");
    static final BufferedImage SPROUT = sprite(
            "          ddddd ",
            "         dggggd ",
            "        dglgggd ",
            "        dggggd  ",
            "  dddd  dggdd   ",
            " dggggd ddd     ",
            " dglgggdd       ",
            "  dggggdd       ",
            "   ddddd        ",
            "       dd       ",
            "       dd       ",
            "    bbbbbbbb    ",
            "   brrrrrrrrb   ",
            "  bbbbbbbbbbbb  ");
    private static final int[] COLORS = {
            0xe7dcb1, 0xd3df9e, 0xc3db91, 0xb5d687, 0xa2cd7a,
            0x94c571, 0x86bb68, 0x78b361, 0x68a85b, 0x599d54
    };
    private static final Color BLADES = new Color(40, 100, 34, 86);
    private static final Color TIPS = new Color(228, 248, 156, 120);
    private static final Color SHADOW = new Color(26, 69, 25, 70);
    private static final Color FOX_DOT = new Color(0xe14916);
    private BufferedImage frame;

    Meadow() {
        setOpaque(false);
    }

    private static BufferedImage sprite(String... rows) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                int rgb = switch (rows[y].charAt(x)) {
                    case '#' -> 0x302b2a;
                    case 'w' -> 0xfffdf2;
                    case 's' -> 0xd3cfc6;
                    case 'p' -> 0xf29998;
                    case 'o' -> 0xff8029;
                    case 'r' -> 0xb84d21;
                    case 'b' -> 0x502e24;
                    case 'g' -> 0x79b74d;
                    case 'l' -> 0xb4dc62;
                    case 'd' -> 0x225d41;
                    default -> -1;
                };
                if (rgb >= 0) {
                    image.setRGB(x, y, 0xff000000 | rgb);
                }
            }
        }
        return image;
    }

    static BufferedImage render(Simulation simulation) {
        Grid grid = simulation.grid();
        // На больших картах рисуем по одному пикселю на клетку.
        int tile = Math.clamp(1920 / Math.max(grid.width(), grid.height()), 1, 48);
        int width = grid.width() * tile;
        int height = grid.height() * tile;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        int max = Math.max(1, simulation.config().maxVegetation());
        Color[] shades = new Color[COLORS.length];
        for (int i = 0; i < shades.length; i++) {
            shades[i] = new Color(COLORS[i]);
        }
        for (int y = 0; y < grid.height(); y++) {
            for (int x = 0; x < grid.width(); x++) {
                int grass = grid.vegetationAt(new Position(x, y));
                int level = (int) (grass * 9L / max);
                if (tile == 1) {
                    image.setRGB(x, y, COLORS[level]);
                } else {
                    g.setColor(shades[level]);
                    g.fillRect(x * tile, y * tile, tile, tile);
                    if (tile >= 20 && level > 1) {
                        drawBlades(g, x, y, tile, level);
                    }
                }
            }
        }
        if (tile >= 16) {
            g.setColor(new Color(44, 80, 31, 32));
            for (int x = 0; x < width; x += tile) {
                g.drawLine(x, 0, x, height);
            }
            for (int y = 0; y < height; y += tile) {
                g.drawLine(0, y, width, y);
            }
        }
        for (Creature animal : simulation.creatures()) {
            int x = animal.position().x() * tile;
            int y = animal.position().y() * tile;
            boolean rabbit = animal.species() == Species.HERBIVORE;
            if (tile < 16) {
                g.setColor(rabbit ? Color.WHITE : FOX_DOT);
                g.fillRect(x, y, tile, tile);
            } else {
                g.setColor(SHADOW);
                g.fillOval(x + tile / 8, y + tile * 3 / 4, 3 * tile / 4, tile / 6);
                boolean left = animal.id() % 2 == 0;
                g.drawImage(rabbit ? RABBIT : FOX, left ? x + tile : x, y + tile / 16,
                        left ? -tile : tile, tile, null);
            }
        }
        g.dispose();
        return image;
    }

    private static void drawBlades(Graphics2D g, int x, int y, int tile, int level) {
        int unit = tile / 14;
        int pattern = x * 31 + y * 17;
        int left = x * tile + tile / 6 + pattern % 7 * unit;
        int top = y * tile + tile / 5 + pattern % 6 * unit;
        g.setColor(BLADES);
        g.fillRect(left, top + unit, unit, unit);
        g.fillRect(left + unit, top + 2 * unit, unit, unit);
        g.fillRect(left + 3 * unit, top, unit, 2 * unit);
        if (level > 5) {
            g.setColor(TIPS);
            g.fillRect(left + 2 * unit, top + unit, unit, 2 * unit);
            g.fillRect(x * tile + tile / 4, y * tile + tile * 3 / 4, 2 * unit, unit);
        }
    }

    void showFrame(BufferedImage image) {
        frame = image;
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (frame == null) {
            return;
        }
        double scale = Math.min((double) getWidth() / frame.getWidth(), (double) getHeight() / frame.getHeight());
        int w = Math.max(1, (int) Math.round(frame.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(frame.getHeight() * scale));
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
        g.clip(new RoundRectangle2D.Double(0, 0, w, h, 22, 22));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(frame, 0, 0, w, h, null);
        g.dispose();
    }
}
