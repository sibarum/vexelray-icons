import sibarum.imagelib.Frames;
import sibarum.imagelib.Imagelib;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * A contact sheet of every SVG under one folder: each icon rasterised by imagelib (the renderer the applications use)
 * at a size, and its path under it. For looking over a set after {@code Extract} has run, and for finding an
 * icon by sight.
 *
 * <pre>
 * java --enable-native-access=ALL-UNNAMED -cp ~/.m2/repository/sibarum/imagelib/imagelib-wrapper/0.1.0-SNAPSHOT/imagelib-wrapper-0.1.0-SNAPSHOT.jar \
 *      tools/Sheet.java utility/small 32 sheets/utility-small.png
 * </pre>
 *
 * A folder whose path says {@code light} is shown on a light ground; everything else on the suite's dark one.
 */
public final class Sheet {

    private static final int COLUMNS = 10;
    private static final int LABEL = 18;
    private static final int PAD = 12;

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            System.err.println("usage: Sheet <folder of .svg> <px> <out.png>");
            System.exit(2);
        }
        Path dir = Path.of(args[0]);
        int px = Integer.parseInt(args[1]);
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(p -> p.toString().endsWith(".svg")).sorted().toList();
        }
        boolean light = dir.toString().replace('\\', '/').contains("light");
        int cellW = Math.max(px, 96) + PAD;
        int cellH = px + LABEL + PAD;
        int rows = (files.size() + COLUMNS - 1) / COLUMNS;
        BufferedImage sheet = new BufferedImage(COLUMNS * cellW + PAD, rows * cellH + PAD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(light ? new Color(0xF4F5F8) : new Color(0x101218));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        for (int i = 0; i < files.size(); i++) {
            int x = PAD + (i % COLUMNS) * cellW;
            int y = PAD + (i / COLUMNS) * cellH;
            String name = dir.relativize(files.get(i)).toString().replace('\\', '/').replaceFirst("\\.svg$", "");
            try {
                Frames f = Imagelib.rasterize(Files.readAllBytes(files.get(i)), px, px);
                g.drawImage(image(f), x + (cellW - PAD - px) / 2, y, null);
            } catch (RuntimeException e) {
                g.setColor(Color.RED);
                g.drawRect(x + (cellW - PAD - px) / 2, y, px - 1, px - 1);
                System.err.println(name + ": " + e.getMessage());
            }
            g.setColor(light ? new Color(0x4A5060) : new Color(0x9AA2B1));
            int w = g.getFontMetrics().stringWidth(name);
            g.drawString(name, x + Math.max(0, (cellW - PAD - w) / 2), y + px + 13);
        }
        g.dispose();
        Path out = Path.of(args[2]);
        if (out.getParent() != null) Files.createDirectories(out.getParent());
        ImageIO.write(sheet, "png", out.toFile());
        System.out.println(out + ": " + files.size() + " icons at " + px + " px");
    }

    /** imagelib's straight RGBA8, top row first, as an image to draw. */
    private static BufferedImage image(Frames f) {
        int w = f.width(), h = f.height();
        byte[] rgba = f.rgba(0);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = (y * w + x) * 4;
                img.setRGB(x, y, (rgba[i + 3] & 0xFF) << 24 | (rgba[i] & 0xFF) << 16 | (rgba[i + 1] & 0xFF) << 8
                        | rgba[i + 2] & 0xFF);
            }
        }
        return img;
    }
}
