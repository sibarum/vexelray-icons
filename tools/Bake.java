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
 *      tools/Bake.java . ../vexelray-gui
 * </pre>
 *
 * (On Windows the class path separator is {@code ;}.) It reads {@code utility/small/<name>-mask.svg} and
 * {@code utility/large/<name>-mask.svg}: an icon is one name, with art at either size or both. Into
 * {@code vexelray-gui-icons} it writes:
 *
 * <ul>
 *   <li>{@code src/main/resources/dev/vexelray/gui/icons/icons.rgba}: the atlas, in the font atlas's layout (magic
 *       {@code VXPX}, width, height, then a zlib stream of RGBA8), so the run time inflates it with
 *       {@code java.util.zip} and decodes no image format;</li>
 *   <li>{@code src/main/java/dev/vexelray/gui/icons/Icon.java}: one constant per name, carrying its cells;</li>
 *   <li>{@code src/main/java/dev/vexelray/gui/icons/AtlasLayout.java}: the atlas's size and its two grids.</li>
 * </ul>
 *
 * And {@code sheets/atlas.png} here, the same atlas to look at. The file-type families go into an atlas of their
 * own, in {@code vexelray-gui-file-icons}, with {@code sheets/file-icons-atlas.png}: see {@link FileIcons}. Every output is overwritten, and is the same bytes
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
            System.err.println("usage: Bake <vexelray-icons folder> <vexelray-gui folder>");
            System.exit(2);
        }
        Path icons = Path.of(args[0]);
        Path gui = Path.of(args[1]);
        utility(icons, gui.resolve("vexelray-gui-icons"));
        FileIcons.bake(icons, gui.resolve("vexelray-gui-file-icons"));
    }

    /** The utility masks, into the atlas every widget draws from. */
    private static void utility(Path icons, Path module) throws IOException {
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

        byte[] atlas = blank(WIDTH, height);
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
                blit(atlas, WIDTH, field(a.large, LARGE_INNER, LARGE_SPREAD), LARGE_CELL,
                        (c % largeCols) * LARGE_CELL, (c / largeCols) * LARGE_CELL);
                largeCell[i] = c;
            }
            if (a.small != null) {
                int c = nextSmall++;
                blit(atlas, WIDTH, field(a.small, SMALL_INNER, SMALL_SPREAD), SMALL_CELL,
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

    private static void blit(byte[] atlas, int width, DistanceField f, int cell, int x0, int y0) {
        if (f.side() != cell) {
            throw new IllegalStateException("a field of " + f.side() + " in a cell of " + cell);
        }
        for (int y = 0; y < cell; y++) {
            System.arraycopy(f.rgba(), y * cell * 4, atlas, ((y0 + y) * width + x0) * 4, cell * 4);
        }
    }

    /** An atlas of {@code w} by {@code h}, opaque, and every texel nobody writes reads as far outside. */
    private static byte[] blank(int w, int h) {
        byte[] atlas = new byte[w * h * 4];
        for (int i = 3; i < atlas.length; i += 4) {
            atlas[i] = (byte) 255;
        }
        return atlas;
    }

    /**
     * The file-type families, into an atlas of their own: only the file browser draws them, and whatever else does
     * wants the whole set. A family is two fields, its sheet (shared with every family of its kind) and its emblem,
     * both on the 16-unit grid, so one grid of small cells holds them: the sheets first, then the emblems. The colours
     * stay out of it; each field is one solid colour, chosen where it is drawn.
     */
    static final class FileIcons {

        static final int INNER = SMALL_INNER;
        static final int SPREAD = SMALL_SPREAD;
        static final int CELL = INNER + 2 * SPREAD;
        static final int COLUMNS = 8;
        static final int WIDTH = COLUMNS * CELL;
        static final String PACKAGE = "dev.vexelray.gui.fileicons";

        /**
         * One family: its name, its sheet's name, whether it has an emblem, its palette row (a hue and an ink for a
         * dark theme and for a light one, {@code #rrggbb}, the inks blank for a family without an emblem) and the
         * extensions it covers, space-separated.
         */
        record Family(String name, String sheet, Path emblem, String darkHue, String darkInk, String lightHue,
                      String lightInk, String extensions) {
        }

        static void bake(Path icons, Path module) throws IOException {
            Path dir = icons.resolve("file-types/families");
            List<Family> families = new ArrayList<>();
            List<String> sheets = new ArrayList<>();
            List<String> rows = Files.readAllLines(dir.resolve("families.tsv"), StandardCharsets.UTF_8);
            for (String row : rows.subList(1, rows.size())) {
                if (row.isBlank()) {
                    continue;
                }
                String[] f = row.split("\t", -1);
                Path emblem = dir.resolve("emblem/" + f[0] + ".svg");
                families.add(new Family(f[0], f[1], Files.exists(emblem) ? emblem : null, f[2], f[3], f[4], f[5],
                        f[6].strip()));
                if (!sheets.contains(f[1])) {
                    sheets.add(f[1]);
                }
            }
            if (families.stream().noneMatch(f -> f.name.equals("unknown"))) {
                throw new IllegalStateException("families.tsv has no unknown family, which an unclaimed extension gets");
            }
            int cells = sheets.size() + (int) families.stream().filter(f -> f.emblem != null).count();
            int height = ceil(cells, COLUMNS) * CELL;
            byte[] atlas = blank(WIDTH, height);
            int next = 0;
            for (String sheet : sheets) {
                place(atlas, dir.resolve("sheet/" + sheet + ".svg"), next++);
            }
            int[] emblem = new int[families.size()];
            for (int i = 0; i < families.size(); i++) {
                emblem[i] = families.get(i).emblem == null ? -1 : next;
                if (emblem[i] >= 0) {
                    place(atlas, families.get(i).emblem, next++);
                }
            }

            Path resources = module.resolve("src/main/resources/" + PACKAGE.replace('.', '/'));
            Path sources = module.resolve("src/main/java/" + PACKAGE.replace('.', '/'));
            Files.createDirectories(resources);
            Files.createDirectories(sources);
            write(resources.resolve("file-icons.rgba"), pixels(atlas, WIDTH, height));
            write(sources.resolve("FileSheet.java"), sheetEnum(sheets).getBytes(StandardCharsets.UTF_8));
            write(sources.resolve("FileFamily.java"), familyEnum(families, emblem).getBytes(StandardCharsets.UTF_8));
            write(sources.resolve("AtlasLayout.java"), layout(height).getBytes(StandardCharsets.UTF_8));
            Path sheet = icons.resolve("sheets/file-icons-atlas.png");
            ImageIO.write(image(atlas, WIDTH, height), "png", sheet.toFile());
            System.out.println(families.size() + " families (" + sheets.size() + " sheets, " + (cells - sheets.size())
                    + " emblems) in a " + WIDTH + " x " + height + " atlas; " + sheet);
        }

        private static void place(byte[] atlas, Path svg, int cell) throws IOException {
            blit(atlas, WIDTH, field(svg, INNER, SPREAD), CELL, (cell % COLUMNS) * CELL, (cell / COLUMNS) * CELL);
        }

        private static String sheetEnum(List<String> sheets) {
            StringBuilder s = new StringBuilder(HEADER).append("package ").append(PACKAGE).append(";\n\n");
            s.append("""
                    /**
                     * The silhouettes every file icon is cut from, one distance field each: what kind of thing a file is.
                     * Every {@link FileFamily} of a kind shares its sheet, filled with the family's own colour.
                     *
                     * <p>Generated by {@code vexelray-icons/tools/Bake.java} from {@code vexelray-icons/file-types/families/sheet}.
                     * Do not edit: draw on the canvas, extract, and bake again.
                     */
                    public enum FileSheet implements dev.vexelray.gui.core.IconSource {

                    """);
            for (int i = 0; i < sheets.size(); i++) {
                s.append("    /** {@code ").append(sheets.get(i)).append("}. */\n");
                s.append("    ").append(constant(sheets.get(i))).append("(").append(i).append(")")
                        .append(i == sheets.size() - 1 ? ";\n" : ",\n");
            }
            s.append("""

                        private final int cell;

                        FileSheet(int cell) {
                            this.cell = cell;
                        }

                        /** The sheet as a field to hand {@code Node.field}, in {@code tint}. One drawing serves every size. */
                        @Override
                        public dev.vexelray.gui.core.ImageField field(float px, dev.vexelray.canvas.Color tint) {
                            return AtlasLayout.cell(cell, tint);
                        }
                    }
                    """);
            return s.toString();
        }

        private static String familyEnum(List<Family> families, int[] emblem) {
            StringBuilder s = new StringBuilder(HEADER).append("package ").append(PACKAGE).append(";\n\n");
            s.append("""
                    /**
                     * Every family of file, by name: its {@link FileSheet} and its emblem, two distance fields drawn one over
                     * the other, the sheet in the family's colour and the emblem in ink. The emblem lies inside the sheet
                     * already, so the two fields are drawn in the same box at the same size.
                     *
                     * <p>Each family carries the canvas's palette row for it, a hue and an ink for a dark theme and for a
                     * light one, and the extensions it covers; {@code FileIconView} draws one in those colours.
                     *
                     * <p>Generated by {@code vexelray-icons/tools/Bake.java} from {@code vexelray-icons/file-types/families}.
                     * Do not edit: draw on the canvas, extract, and bake again.
                     */
                    public enum FileFamily {

                    """);
            for (int i = 0; i < families.size(); i++) {
                Family f = families.get(i);
                s.append("    /** {@code ").append(f.name()).append("}").append(f.emblem() == null ? ": the sheet alone" : "")
                        .append(". */\n");
                s.append("    ").append(constant(f.name())).append("(\"").append(f.name()).append("\", FileSheet.")
                        .append(constant(f.sheet())).append(", ").append(emblem[i]).append(",\n            ")
                        .append(hex(f.darkHue())).append(", ").append(hex(f.darkInk())).append(", ")
                        .append(hex(f.lightHue())).append(", ").append(hex(f.lightInk())).append(", \"")
                        .append(f.extensions()).append("\")").append(i == families.size() - 1 ? ";\n" : ",\n");
            }
            s.append("""

                        private static final java.util.Map<String, FileFamily> BY_EXTENSION = byExtension();

                        private final String file;
                        private final FileSheet sheet;
                        private final int emblem;
                        private final dev.vexelray.canvas.Color darkHue;
                        private final dev.vexelray.canvas.Color darkInk;
                        private final dev.vexelray.canvas.Color lightHue;
                        private final dev.vexelray.canvas.Color lightInk;
                        private final java.util.List<String> extensions;

                        FileFamily(String file, FileSheet sheet, int emblem, int darkHue, int darkInk, int lightHue,
                                   int lightInk, String extensions) {
                            this.file = file;
                            this.sheet = sheet;
                            this.emblem = emblem;
                            this.darkHue = dev.vexelray.canvas.Color.rgb(darkHue);
                            this.darkInk = darkInk < 0 ? null : dev.vexelray.canvas.Color.rgb(darkInk);
                            this.lightHue = dev.vexelray.canvas.Color.rgb(lightHue);
                            this.lightInk = lightInk < 0 ? null : dev.vexelray.canvas.Color.rgb(lightInk);
                            this.extensions = extensions.isEmpty() ? java.util.List.of() : java.util.List.of(extensions.split(" "));
                        }

                        /** The family's name in the set: {@code vexelray-icons/file-types/families/emblem/<name>.svg}. */
                        public String file() {
                            return file;
                        }

                        /** The silhouette, drawn first, in the family's colour. */
                        public FileSheet sheet() {
                            return sheet;
                        }

                        /** The emblem, drawn over the sheet in ink; null for a family that is its sheet alone. */
                        public dev.vexelray.gui.core.IconSource emblem() {
                            return emblem < 0 ? null : (px, tint) -> AtlasLayout.cell(emblem, tint);
                        }

                        /** The sheet's colour on a dark theme or a light one: the canvas's palette row. */
                        public dev.vexelray.canvas.Color hue(boolean dark) {
                            return dark ? darkHue : lightHue;
                        }

                        /** The emblem's colour on a dark theme or a light one; null for a family that is its sheet alone. */
                        public dev.vexelray.canvas.Color ink(boolean dark) {
                            return dark ? darkInk : lightInk;
                        }

                        /** The extensions this family covers, lower case and without the dot; none for folders and unknown. */
                        public java.util.List<String> extensions() {
                            return extensions;
                        }

                        /** The family named {@code file} in the set, or null if there is none. */
                        public static FileFamily named(String file) {
                            for (FileFamily family : values()) {
                                if (family.file.equals(file)) {
                                    return family;
                                }
                            }
                            return null;
                        }

                        /** The family of an extension, without its dot, in any case; {@link #UNKNOWN} when none claims it. */
                        public static FileFamily ofExtension(String extension) {
                            return BY_EXTENSION.getOrDefault(extension.toLowerCase(java.util.Locale.ROOT), UNKNOWN);
                        }

                        private static java.util.Map<String, FileFamily> byExtension() {
                            java.util.Map<String, FileFamily> m = new java.util.HashMap<>();
                            for (FileFamily family : values()) {
                                for (String e : family.extensions) {
                                    FileFamily other = m.putIfAbsent(e, family);
                                    if (other != null) {
                                        throw new IllegalStateException("." + e + " is claimed by " + other + " and " + family);
                                    }
                                }
                            }
                            return java.util.Map.copyOf(m);
                        }
                    }
                    """);
            return s.toString();
        }

        /** A palette entry as a Java int literal; {@code -1} for a blank one. */
        private static String hex(String color) {
            return color.isBlank() ? "-1" : "0x" + color.strip().substring(1).toLowerCase(Locale.ROOT);
        }

        private static String layout(int height) {
            return HEADER + "package " + PACKAGE + ";\n\n" + """
                    import dev.vexelray.canvas.Color;
                    import dev.vexelray.gui.core.ImageField;
                    import dev.vexelray.gui.core.ImageRegion;

                    /** Where each cell of the file-icon atlas is. Generated by {@code vexelray-icons/tools/Bake.java} with the atlas. */
                    final class AtlasLayout {

                        static final int WIDTH = %d;
                        static final int HEIGHT = %d;
                        static final int INNER = %d;
                        static final int SPREAD = %d;
                        static final int CELL = INNER + 2 * SPREAD;
                        static final int COLUMNS = %d;

                        private AtlasLayout() {
                        }

                        static ImageField cell(int cell, Color tint) {
                            int x = (cell %% COLUMNS) * CELL;
                            int y = (cell / COLUMNS) * CELL;
                            ImageRegion region = new ImageRegion((float) x / WIDTH, (float) y / HEIGHT,
                                    (float) (x + CELL) / WIDTH, (float) (y + CELL) / HEIGHT);
                            return new ImageField(FileIconAtlas.INSTANCE, region, CELL, SPREAD, tint);
                        }
                    }
                    """.formatted(WIDTH, height, INNER, SPREAD, COLUMNS);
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

    /** {@code pin-up} as {@code PIN_UP}; a name that starts with a number has it moved last: {@code 3d-models}, {@code MODELS_3D}. */
    static String constant(String name) {
        String s = name.replaceFirst("^([0-9][a-z0-9]*)-(.+)$", "$2-$1");
        return s.toUpperCase(Locale.ROOT).replace('-', '_');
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
