package cn.xianmen.core;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** A walled Chinese town seen from above. One shared ink stamp for all regional maps. */
final class AtlasCity {
    private static final Color INK = new Color(0x353e35);
    private static final Color JADE = new Color(0x24484a);
    private static final Color TILE = new Color(0x476762);
    private static final Color EARTH = new Color(0x9c865a);
    private static final Color STONE = new Color(0xb6ad89);
    private static final Color SAND = new Color(0xe5ce94);
    private static final Color WOOD = new Color(0x763222);
    private static final Color RED = new Color(0xb34129);
    private static final Color GOLD = new Color(0xe2b862);
    private static final Color GATE = new Color(0x372d24);
    private static final BufferedImage STAMP = render();

    private AtlasCity() {}

    static void draw(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(STAMP, -44, -36, 88, 68, null);
    }

    private static BufferedImage render() {
        // Render the masonry and eaves once at high resolution, off the game thread.
        var image = new BufferedImage(352, 272, BufferedImage.TYPE_INT_ARGB_PRE);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(2, 2);
            g.translate(88, 72);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            // A shallow moat and the causeway leading to the southern gate.
            polygon(g, new Color(0x564928), -57,-45, 58,-45, 82,53, 76,57, -77,57, -81,51);
            polygon(g, new Color(0x628d7e), -57,-44, 57,-44, 80,52, 75,55, -75,55, -80,52);
            polygon(g, SAND, -54,-41, 54,-41, 74,50, -74,50);
            polygon(g, EARTH, -52,-41, 52,-41, 70,48, -70,48);
            polygon(g, SAND, -8,41, 8,41, 11,59, -11,59);
            g.setColor(EARTH);
            for (int y = 49; y <= 57; y += 3) g.drawLine(-8, y, 8, y);

            // North wall and the four wards lining the main avenues.
            polygon(g, INK, -51,-46, 51,-46, 67,33, -67,33);
            polygon(g, new Color(0xb09561), -49,-37, 49,-37, 64,31, -64,31);
            polygon(g, SAND, -3,-38, 3,-38, 6,35, -6,35);
            g.fillRect(-56, -4, 112, 6);
            g.setColor(new Color(0x526748));
            for (int x : new int[]{-21, 17}) {
                g.fillOval(x, -35, 6, 8);
                g.fillOval(x - 1, -32, 8, 5);
            }
            wall(g, -49, -47, 98, 9);
            for (int side : new int[]{-1, 1}) {
                tower(g, side * 49, -38, 9, true);
                for (int row = 0; row < 4; row++) {
                    int y = -24 + row * 11 + (row >= 2 ? 6 : 0);
                    for (int col = 0; col < 3; col++) {
                        int x = side * (13 + col * (14 + row));
                        if (row == 0 && col == 0) continue;
                        house(g, x, y, 7 + row / 2, (row + col + side) % 3 == 0);
                    }
                }
            }
            pavilion(g, 0, -23, 15, 9);
            for (int side : new int[]{-1, 1}) {
                var mirror = (Graphics2D)g.create();
                try {
                    mirror.scale(side, 1);
                    flank(mirror, side > 0);
                } finally { mirror.dispose(); }
            }

            // A broad stone curtain, four corner towers and a double-eaved gatehouse.
            wall(g, -65, 28, 130, 17);
            for (int side : new int[]{-1, 1}) {
                tower(g, side * 64, 44, 11, false);
                banner(g, side * 19, 23, side);
            }
            polygon(g, INK, -17,23, 17,23, 20,47, -20,47);
            polygon(g, STONE, -15,24, 15,24, 18,45, -18,45);
            g.setColor(SAND);
            g.fillRoundRect(-9, 28, 18, 19, 16, 16);
            g.setColor(GATE);
            g.fillRoundRect(-7, 30, 14, 16, 14, 14);
            g.fillRect(-7, 38, 14, 9);
            pavilion(g, 0, 23, 21, 10);
            pavilion(g, 0, 11, 15, 7);
            g.setColor(GOLD);
            g.fillRect(-5, 16, 10, 4);
        } finally { g.dispose(); }
        return image;
    }

    private static void flank(Graphics2D g, boolean shaded) {
        polygon(g, INK, 44,-47, 55,-47, 71,44, 59,33);
        polygon(g, shaded ? EARTH : STONE, 50,-44, 54,-44, 69,41, 63,37);
        polygon(g, SAND, 45,-45, 52,-45, 66,30, 59,30);
        for (int i = 0; i < 10; i++) {
            int x = 51 + (i * 3) / 2, y = -38 + i * 7;
            polygon(g, INK, x-2,y-3, x+3,y-3, x+4,y+2, x-1,y+2);
            g.setColor(STONE);
            g.fillRect(x-1, y-3, 4, 3);
        }
    }

    private static void wall(Graphics2D g, int x, int y, int width, int height) {
        g.setColor(INK);
        g.fillRect(x, y, width, height + 2);
        g.setColor(STONE);
        g.fillRect(x + 1, y + 2, width - 2, height - 2);
        g.setColor(new Color(0x867e64));
        for (int j = 5; j < height; j += 4) {
            g.drawLine(x + 1, y + j, x + width - 1, y + j);
            for (int i = 4 + j % 8; i < width - 2; i += 10) g.drawLine(x + i, y + j - 3, x + i, y + j);
        }
        for (int i = x; i < x + width - 3; i += 8) {
            g.setColor(INK);
            g.fillRect(i, y - 4, 6, 5);
            g.setColor(SAND);
            g.fillRect(i + 1, y - 3, 4, 3);
        }
    }

    private static void house(Graphics2D g, int x, int y, int r, boolean umber) {
        g.setColor(WOOD);
        g.fillRect(x - r + 2, y - 3, r * 2 - 4, 5);
        g.setColor(SAND);
        g.fillRect(x - r + 3, y - 2, 2 * r - 7, 3);
        g.setColor(WOOD);
        g.fillRect(x - 1, y - 1, 2, 3);
        polygon(g, umber ? WOOD : JADE, x-r-1,y-5, x-r+2,y-6, x-r+4,y-9,
            x+r-4,y-9, x+r-2,y-6, x+r+1,y-5, x+r-1,y-2, x-r+1,y-2);
        g.setColor(umber ? EARTH : TILE);
        g.drawLine(x - r + 4, y - 8, x + r - 4, y - 8);
    }

    private static void tower(Graphics2D g, int x, int y, int r, boolean rear) {
        int h = rear ? 11 : 16;
        g.setColor(INK);
        g.fillRect(x - r, y - h, r * 2, h + 2);
        g.setColor(STONE);
        g.fillRect(x - r + 2, y - h + 2, r * 2 - 4, h - 2);
        g.setColor(EARTH);
        g.fillRect(x + r - 5, y - h + 2, 3, h - 2);
        g.setColor(INK);
        for (int i = -4; i <= 4; i += 8) g.fillRect(x + i - 1, y - h + 5, 2, 4);
        pavilion(g, x, y - h, r + 3, 8);
    }

    private static void banner(Graphics2D g, int x, int bottom, int side) {
        int y = bottom - 24;
        g.setColor(INK);
        g.drawLine(x, y, x, bottom);
        polygon(g, RED, x,y+1, x+side*15,y+3, x+side*11,y+6, x+side*14,y+10, x,y+9);
        g.setColor(GOLD);
        g.fillOval(x - 2, y - 2, 4, 4);
    }

    private static void pavilion(Graphics2D g, int x, int y, int r, int h) {
        g.setColor(WOOD);
        g.fillRect(x - r + 4, y - h, r * 2 - 8, h);
        g.setColor(SAND);
        for (int i = -r + 6; i <= r - 6; i += 5) g.fillRect(x + i, y - h + 2, 2, h - 3);
        int e = y - h;
        var roof = new Path2D.Double();
        roof.moveTo(x - r, e - 4);
        roof.quadTo(x - r * .55, e - 2, x - r * .33, e - 10);
        roof.lineTo(x + r * .33, e - 10);
        roof.quadTo(x + r * .55, e - 2, x + r, e - 4);
        roof.lineTo(x + r - 3, e + 1);
        roof.lineTo(x - r + 3, e + 1);
        roof.closePath();
        g.setColor(JADE);
        g.fill(roof);
        g.setColor(TILE);
        for (int i = -r + 7; i <= r - 7; i += 4) g.drawLine(x + i / 2, e - 8, x + i, e - 2);
        g.setColor(GOLD);
        g.drawLine(x - r / 3 - 2, e - 10, x + r / 3 + 2, e - 10);
        g.drawLine(x - r + 3, e + 1, x + r - 3, e + 1);
    }

    private static void polygon(Graphics2D g, Color color, int... points) {
        var path = new Path2D.Float();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.closePath();
        g.setColor(color);
        g.fill(path);
    }
}
