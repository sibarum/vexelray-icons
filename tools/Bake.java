import dev.vexelray.canvas.DistanceField;
import sibarum.imagelib.Imagelib;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Bakes every mask into one atlas of signed distance fields, and writes the {@code Icon} enum that names them: what
 * {@code vexelray-msdf-maven-plugin} is to the fonts, this is to the icons. The applications then draw any icon at any
 * size and colour from one texture, and nothing at run time reads an SVG.
 *
 * <pre>
 * java --enable-native-access=ALL-UNNAMED \
 *      -cp ~/.m2/repository/sibarum/imagelib/imagelib-wrapper/0.1.0-SNAPSHOT/imagelib-wrapper-0.1.0-SNAPSHOT.jar:\
 *          ~/.m2/repository/dev/vexelray/vexelray-canvas/0.1.0-SNAPSHOT/vexelray-canvas-0.1.0-SNAPSHOT.jar \
 *      tools/Bake.java . ../vexelray-gui/vexelray-gui-icons
 * </pre>
 *
 * (On Windows the class path separator is {@code ;}.) It reads {@code utility/small/<name>-mask.svg} and
 * {@code utility/large/<name>-mask.svg}: an icon is one name, with art at either size or both. Into the module it
 * writes:
 *
 * <ul>
 *   <li>{@code src/main/resources/dev/vexelray/gui/icons/icons.rgba}: the atlas, in the font atlas's layout (magic
 *       {@code VXPX}, width, height, then a zlib stream of RGBA8), so the run time inflates it with
 *       {@code java.util.zip} and decodes no image format;</li>
 *   <li>{@code src/main/java/dev/vexelray/gui/icons/Icon.java}: one constant per name, carrying its cells;</li>
 *   <li>{@code src/main/java/dev/vexelray/gui/icons/AtlasLayout.java}: the atlas's size and its two grids.</li>
 * </ul>
 *
 * And {@code sheets/atlas.png} here, the same atlas to look at. Every output is overwritten, and is the same bytes
 * for the same art, so a bake that changed nothing changes no file.
 *
 * <p><b>Two grids.</b> Large art (a 64-unit grid, detailed) bakes into {@value #LARGE_INNER}-texel cells with
 * {@value #LARGE_SPREAD} of margin; small art (a 16-unit pixel grid, redrawn rather than shrunk) into
 * {@value #SMALL_INNER}-texel cells with {@value #SMALL_SPREAD}. The margin is a quarter of the shape either way: as
 * far as a glow or a shadow reaches. Large cells fill the top of the atlas, small ones the rows under them.
 */
public final class Bake {

    static final int LARGE_INNER = 64;
    static final int LARGE_SPREAD = 16;
    static final int SMALL_INNER = 48;
    static final int SMALL_SPREAD = 12;
    static final int LARGE_CELL = LARGE_INNER + 2 * LARGE_SPREAD;
    static final int SMALL_CELL = SMALL_INNER + 2 * SMALL_SPREAD;
    /** Wide enough for a whole number of either cell, and square-ish for the set as it is. */
    static final int WIDTH = 1152;

    static final String PACKAGE = "dev.vexelray.gui.icons";

    record Art(String name, Path small, Path large) {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: Bake <vexelray-icons folder> <vexelray-gui-icons module folder>");
            System.exit(2);
        }
        Path icons = Path.of(args[0]);
        Path module = Path.of(args[1]);

        Map<String, Path[]> found = new TreeMap<>();
        collect(icons.resolve("utility/small"), found, 0);
        collect(icons.resolve("utility/large"), found, 1);
        List<Art> art = new ArrayList<>();
        found.forEach((name, p) -> art.add(new Art(name, p[0], p[1])));

        int largeCols = WIDTH / LARGE_CELL;
        int smallCols = WIDTH / SMALL_CELL;
        int largeCount = (int) art.stream().filter(a -> a.large != null).count();
        int smallCount = (int) art.stream().filter(a -> a.small != null).count();
        int smallTop = ceil(largeCount, largeCols) * LARGE_CELL;
        int height = smallTop + ceil(smallCount, smallCols) * SMALL_CELL;

        byte[] atlas = new byte[WIDTH * height * 4];
        for (int i = 3; i < atlas.length; i += 4) {
            atlas[i] = (byte) 255;   // opaque, and every texel nobody wrote reads as far outside
        }
        int[] smallCell = new int[art.size()];
        int[] largeCell = new int[art.size()];
        int nextLarge = 0;
        int nextSmall = 0;
        for (int i = 0; i < art.size(); i++) {
            Art a = art.get(i);
            largeCell[i] = -1;
            smallCell[i] = -1;
            if (a.large != null) {
                int c = nextLarge++;
                blit(atlas, field(a.large, LARGE_INNER, LARGE_SPREAD), LARGE_CELL,
                        (c % largeCols) * LARGE_CELL, (c / largeCols) * LARGE_CELL);
                largeCell[i] = c;
            }
            if (a.small != null) {
                int c = nextSmall++;
                blit(atlas, field(a.small, SMALL_INNER, SMALL_SPREAD), SMALL_CELL,
                        (c % smallCols) * SMALL_CELL, smallTop + (c / smallCols) * SMALL_CELL);
                smallCell[i] = c;
            }
        }

        Path resources = module.resolve("src/main/resources/" + PACKAGE.replace('.', '/'));
        Path sources = module.resolve("src/main/java/" + PACKAGE.replace('.', '/'));
        Files.createDirectories(resources);
        Files.createDirectories(sources);
        write(resources.resolve("icons.rgba"), pixels(atlas, WIDTH, height));
        write(sources.resolve("Icon.java"), iconEnum(art, smallCell, largeCell).getBytes(StandardCharsets.UTF_8));
        write(sources.resolve("AtlasLayout.java"), layout(height, smallTop, largeCols, smallCols)
                .getBytes(StandardCharsets.UTF_8));
        Path sheet = icons.resolve("sheets/atlas.png");
        Files.createDirectories(sheet.getParent());
        ImageIO.write(image(atlas, WIDTH, height), "png", sheet.toFile());
        System.out.println(art.size() + " icons (" + largeCount + " large, " + smallCount + " small) in a "
                + WIDTH + " x " + height + " atlas; " + sheet);
    }

    /** Every {@code <name>-mask.svg} in {@code dir}, into slot {@code slot} of its name's pair. */
    private static void collect(Path dir, Map<String, Path[]> found, int slot) throws IOException {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : s.filter(p -> p.getFileName().toString().endsWith("-mask.svg")).sorted().toList()) {
                String name = p.getFileName().toString().replaceFirst("-mask\\.svg$", "");
                found.computeIfAbsent(name, k -> new Path[2])[slot] = p;
            }
        }
    }

    /** The mask at {@code svg}, rasterised finely and made into a field. */
    private static DistanceField field(Path svg, int inner, int spread) throws IOException {
        int fine = DistanceField.maskSide(inner);
        byte[] mask = Imagelib.rasterize(Files.readAllBytes(svg), fine, fine).rgba(0);
        return DistanceField.of(mask, inner, spread);
    }

    private static void blit(byte[] atlas, DistanceField f, int cell, int x0, int y0) {
        if (f.side() != cell) {
            throw new IllegalStateException("a field of " + f.side() + " in a cell of " + cell);
        }
        for (int y = 0; y < cell; y++) {
            System.arraycopy(f.rgba(), y * cell * 4, atlas, ((y0 + y) * WIDTH + x0) * 4, cell * 4);
        }
    }

    /** The font atlas's layout: VXPX, width, height, then the RGBA8 deflated. */
    private static byte[] pixels(byte[] rgba, int w, int h) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(0x56585058);
        out.writeInt(w);
        out.writeInt(h);
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try (DeflaterOutputStream z = new DeflaterOutputStream(out, deflater)) {
            z.write(rgba);
        }
        deflater.end();
        return bytes.toByteArray();
    }

    /** Writes only if the bytes differ, so a bake that changed nothing leaves every file's time alone too. */
    private static void write(Path path, byte[] bytes) throws IOException {
        if (Files.exists(path) && java.util.Arrays.equals(Files.readAllBytes(path), bytes)) {
            System.out.println("unchanged " + path);
            return;
        }
        Files.write(path, bytes);
        System.out.println("wrote " + path);
    }

    private static String iconEnum(List<Art> art, int[] small, int[] large) {
        StringBuilder s = new StringBuilder();
        s.append(HEADER).append("package ").append(PACKAGE).append(";\n\n");
        s.append("""
                /**
                 * Every icon in the suite's set, by name: one distance field per drawing, all in one atlas the renderer
                 * uploads itself. {@code Icon.SAVE.field(16, tint)} is a field to hand a node; {@link IconView} is a node
                 * that shows one and keeps it right as it resizes and changes state.
                 *
                 * <p>Each icon has art at one size or both: small (a 16-unit pixel grid, for 24 px and under) and large (a
                 * 64-unit grid, above). {@link #field(float, dev.vexelray.canvas.Color)} picks by the size it is drawn at,
                 * and falls back to whichever exists.
                 *
                 * <p>Generated by {@code vexelray-icons/tools/Bake.java} from the art in {@code vexelray-icons/utility}. Do not
                 * edit: draw on the canvas, extract, and bake again.
                 */
                public enum Icon implements dev.vexelray.gui.core.IconSource {

                """);
        for (int i = 0; i < art.size(); i++) {
            Art a = art.get(i);
            s.append("    /** {@code ").append(a.name()).append("}");
            if (a.small == null || a.large == null) {
                s.append(": ").append(a.small == null ? "large" : "small").append(" art only");
            }
            s.append(". */\n");
            s.append("    ").append(constant(a.name())).append("(\"").append(a.name()).append("\", ")
                    .append(small[i]).append(", ").append(large[i]).append(")")
                    .append(i == art.size() - 1 ? ";\n" : ",\n");
        }
        s.append("""

                    private final String file;
                    private final int small;
                    private final int large;

                    Icon(String file, int small, int large) {
                        this.file = file;
                        this.small = small;
                        this.large = large;
                    }

                    /** The art's name in the set: {@code vexelray-icons/utility/<size>/<name>-mask.svg}. */
                    public String file() {
                        return file;
                    }

                    /** Whether there is art drawn for {@code size}, rather than the other size standing in. */
                    public boolean drawn(IconSize size) {
                        return (size == IconSize.SMALL ? small : large) >= 0;
                    }

                    /**
                     * This icon as a field to hand {@code Node.field}, drawn {@code px} pixels square in {@code tint}: the
                     * small art at {@link IconSize#SMALL_MAX} px and under, the large above, either standing in for the other
                     * where only one is drawn.
                     */
                    @Override
                    public dev.vexelray.gui.core.ImageField field(float px, dev.vexelray.canvas.Color tint) {
                        return field(IconSize.forPixels(px), tint);
                    }

                    /** This icon's art for {@code size} (or the other size's, if only that is drawn) as a field. */
                    public dev.vexelray.gui.core.ImageField field(IconSize size, dev.vexelray.canvas.Color tint) {
                        boolean useSmall = size == IconSize.SMALL ? small >= 0 : large < 0;
                        return useSmall
                                ? AtlasLayout.small(small, tint)
                                : AtlasLayout.large(large, tint);
                    }

                    /** The icon named {@code file} in the set, or null if there is none. */
                    public static Icon named(String file) {
                        for (Icon icon : values()) {
                            if (icon.file.equals(file)) {
                                return icon;
                            }
                        }
                        return null;
                    }
                }
                """);
        return s.toString();
    }

    private static String layout(int height, int smallTop, int largeCols, int smallCols) {
        return HEADER + "package " + PACKAGE + ";\n\n" + """
                import dev.vexelray.canvas.Color;
                import dev.vexelray.gui.core.ImageField;
                import dev.vexelray.gui.core.ImageRegion;

                /** Where each cell of the icon atlas is. Generated by {@code vexelray-icons/tools/Bake.java} with the atlas. */
                final class AtlasLayout {

                    static final int WIDTH = %d;
                    static final int HEIGHT = %d;
                    static final int LARGE_INNER = %d;
                    static final int LARGE_SPREAD = %d;
                    static final int SMALL_INNER = %d;
                    static final int SMALL_SPREAD = %d;
                    static final int LARGE_CELL = LARGE_INNER + 2 * LARGE_SPREAD;
                    static final int SMALL_CELL = SMALL_INNER + 2 * SMALL_SPREAD;
                    static final int LARGE_COLUMNS = %d;
                    static final int SMALL_COLUMNS = %d;
                    /** The first row of small cells, in texels from the top. */
                    static final int SMALL_TOP = %d;

                    private AtlasLayout() {
                    }

                    static ImageField large(int cell, Color tint) {
                        return field(LARGE_CELL, LARGE_SPREAD, (cell %% LARGE_COLUMNS) * LARGE_CELL,
                                (cell / LARGE_COLUMNS) * LARGE_CELL, tint);
                    }

                    static ImageField small(int cell, Color tint) {
                        return field(SMALL_CELL, SMALL_SPREAD, (cell %% SMALL_COLUMNS) * SMALL_CELL,
                                SMALL_TOP + (cell / SMALL_COLUMNS) * SMALL_CELL, tint);
                    }

                    private static ImageField field(int side, int spread, int x, int y, Color tint) {
                        ImageRegion region = new ImageRegion((float) x / WIDTH, (float) y / HEIGHT,
                                (float) (x + side) / WIDTH, (float) (y + side) / HEIGHT);
                        return new ImageField(IconAtlas.INSTANCE, region, side, spread, tint);
                    }
                }
                """.formatted(WIDTH, height, LARGE_INNER, LARGE_SPREAD, SMALL_INNER, SMALL_SPREAD, largeCols,
                smallCols, smallTop);
    }

    private static final String HEADER = "// Generated by vexelray-icons/tools/Bake.java. Do not edit: bake again.\n";

    /** {@code pin-up} as {@code PIN_UP}. */
    static String constant(String name) {
        return name.toUpperCase(Locale.ROOT).replace('-', '_');
    }

    private static int ceil(int n, int per) {
        return (n + per - 1) / per;
    }

    private static BufferedImage image(byte[] rgba, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = rgba[(y * w + x) * 4] & 0xFF;
                img.setRGB(x, y, v << 16 | v << 8 | v);
            }
        }
        return img;
    }
}
