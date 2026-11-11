import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes the icons off the design canvas and writes each as a standalone SVG.
 *
 * <pre>
 * java tools/Extract.java &lt;canvas project folder&gt; &lt;vexelray-icons folder&gt;
 * </pre>
 *
 * The canvas folder is the canvas's {@code project/} as the Artifact tool saves it: one {@code .dc.html} per artboard.
 * Each artboard lays its icons out differently, so each has a reader of its own below, and every reader names an icon
 * from the labels the artboard prints beside it. The rest is the same for all of them:
 *
 * <ul>
 *   <li>An icon's {@code width} and {@code height} become its {@code viewBox}'s, so the file opens at the size it was
 *       drawn on, and a consumer rasterises it at whatever size it wants.</li>
 *   <li>A reference to a gradient, mask or clip defined in another icon on the page (an HTML page lets one SVG use
 *       another's definitions) has that definition copied in, so the file stands alone.</li>
 *   <li>A small drawing that is the large one again, only shown smaller, is not written twice.</li>
 * </ul>
 *
 * Prints what it wrote, and why it skipped anything. Run it whenever the canvas changes; it overwrites.
 */
public class Extract {

    private static final Pattern SVG = Pattern.compile("<svg\\b.*?</svg>", Pattern.DOTALL);
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern ID = Pattern.compile("\\bid=\"([^\"]+)\"");
    private static final Pattern REF = Pattern.compile("url\\(#([^)]+)\\)|href=\"#([^\"]+)\"");
    private static final Pattern SVG_TEXT = Pattern.compile("<text\\b[^>]*>([^<]*)</text>");
    private static final Pattern WIDTH = Pattern.compile("<svg\\b[^>]*?\\bwidth=\"([0-9.]+)\"");
    private static final Pattern VIEWBOX = Pattern.compile("viewBox=\"0 0 ([0-9.]+) ([0-9.]+)\"");

    /** One thing on an artboard, in page order: an icon, or a run of text between icons. */
    record Token(String svg, String text) {
        boolean isSvg() { return svg != null; }
        int width() {
            Matcher m = WIDTH.matcher(svg);
            return m.find() ? (int) Double.parseDouble(m.group(1)) : 0;
        }
        /** The words the icon itself draws, such as a file type's band. */
        String inner() {
            Matcher m = SVG_TEXT.matcher(svg);
            return m.find() ? m.group(1).strip() : "";
        }
    }

    private final Path out;
    private final Map<String, String> written = new TreeMap<>();
    private String page;
    private Map<String, String> defs;

    Extract(Path out) {
        this.out = out;
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: java tools/Extract.java <canvas project folder> <vexelray-icons folder>");
            System.exit(2);
        }
        Path in = Path.of(args[0]);
        Extract x = new Extract(Path.of(args[1]));
        x.utility(in.resolve("UtilityLarge.dc.html"), "utility/large");
        x.utility(in.resolve("UtilitySmall.dc.html"), "utility/small");
        x.utility(in.resolve("UtilityChromeLarge.dc.html"), "utility/large");
        x.utility(in.resolve("UtilityChromeSmall.dc.html"), "utility/small");
        x.fileTypes(in.resolve("FileTypes.dc.html"), "file-types/dark");
        x.fileTypes(in.resolve("FileTypesLight.dc.html"), "file-types/light");
        x.families(in.resolve("FileFamilies.dc.html"), in.resolve("FileAnatomy.dc.html"), "file-types/families");
        x.java(in.resolve("JavaIcons.dc.html"), "java/dark");
        x.java(in.resolve("JavaIconsLight.dc.html"), "java/light");
        x.apps(in.resolve("Main.dc.html"), "apps");
        x.windowKinds(in.resolve("VexTerminal.dc.html"), "apps/vex/terminal");
        x.windowKinds(in.resolve("Maistro.dc.html"), "apps/maistro");
        x.windowKinds(in.resolve("Inspector.dc.html"), "apps/inspector");
        x.backgrounds(in.resolve("Background.dc.html"), "apps");
        x.pairs(in.resolve("WindowShell.dc.html"), "utility", Set.of("window", "shell"));
        x.keys(in.resolve("KeyboardKeys.dc.html"), "utility/large");
        System.out.println(x.written.size() + " files");
    }

    // -- the artboards ----------------------------------------------------------------------------------------

    /**
     * A card per icon: the colour drawing, then the mask, then (small art) the same two at true size, then the
     * icon's name and its id, the id in lower case with hyphens. The mask is written to be tinted: its one colour
     * becomes {@code currentColor}, and the root's {@code color} says what it was.
     */
    void utility(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        List<String> card = new ArrayList<>();
        for (Token t : tokens) {
            if (t.isSvg()) {
                card.add(t.svg());
            } else if (t.text().matches("[a-z][a-z0-9]*(-[a-z0-9]+)*") && card.size() >= 2) {
                write(dir + "/" + t.text() + ".svg", card.get(0));
                write(dir + "/" + t.text() + "-mask.svg", tintable(card.get(1)));
                card.clear();
            }
        }
        expectEmpty(card, file);
    }

    /**
     * Keyboard keys: a card per key as {@link #utility} reads them (colour, mask, the key's name, its id), then the
     * function keys and the caps shown in place, which are not cards. Large art only; it stands in at 16 px.
     *
     * <p>A cap that spells its key in words ({@code key-ctrl-win}, {@code key-alt-win}, F1 to F12) is not written:
     * its letters would bake in whatever font the build machine has, and a square cap holds "Ctrl" a few pixels high
     * in a menu. The GUI draws those caps itself (vexelray-gui's {@code ChordView}), in these caps' proportions but as
     * wide as the word, so the board is their reference rather than their source.
     */
    void keys(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        List<String> card = new ArrayList<>();
        for (Token t : tokens) {
            if (t.isSvg()) {
                card.add(t.svg());
            } else if (t.text().equals("Function keys")) {
                break;
            } else if (t.text().matches("key(-[a-z0-9]+)+") && card.size() >= 2) {
                if (!card.get(1).contains("<text")) {
                    write(dir + "/" + t.text() + ".svg", card.get(0));
                    write(dir + "/" + t.text() + "-mask.svg", tintable(card.get(1)));
                }
                card.clear();
            }
        }
        // What follows the cards (the function keys, the caps in place) is shown, not named, so nothing is left over.
    }

    /**
     * A card per icon, large art and small side by side: the large colour drawing and its mask, the small two shown at
     * 64, the same two at true size, the small at 32, then the icon's name and its id. The board weighs candidates
     * against each other (three shells), so only the ids in {@code chosen} are written; the rest stay on the board.
     */
    void pairs(Path file, String dir, Set<String> chosen) throws IOException {
        List<Token> tokens = load(file);
        List<String> card = new ArrayList<>();
        for (Token t : tokens) {
            if (t.isSvg()) {
                card.add(t.svg());
            } else if (t.text().matches("[a-z][a-z0-9]*(-[a-z0-9]+)*") && card.size() == 7) {
                if (chosen.contains(t.text())) {
                    write(dir + "/large/" + t.text() + ".svg", card.get(0));
                    write(dir + "/large/" + t.text() + "-mask.svg", tintable(card.get(1)));
                    write(dir + "/small/" + t.text() + ".svg", card.get(4));
                    write(dir + "/small/" + t.text() + "-mask.svg", tintable(card.get(5)));
                }
                card.clear();
            }
        }
    }

    /**
     * A group per kind of file: its name, "N types", the small drawing at 24 and at 16, then one large drawing per
     * extension, named by the band it draws or the label under it.
     */
    void fileTypes(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        String group = null;
        List<Token> small = new ArrayList<>();
        Token pending = null;   // a large drawing waiting for the label that may follow it
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (!t.isSvg() && t.text().matches("\\d+ types?") && i > 0) {
                if (pending != null) { writeLarge(dir, pending, group); pending = null; }
                group = slug(tokens.get(i - 1).text());
                small.clear();
                continue;
            }
            if (group == null) continue;
            if (t.isSvg() && t.width() < 64) {
                small.add(t);
                if (small.size() == 2) writeSmall(dir + "/small", group, small.get(0).svg(), small.get(1).svg());
            } else if (t.isSvg()) {
                if (pending != null) writeLarge(dir, pending, group);
                pending = null;
                // A drawing that names itself needs no label; the text after it is the next group's name.
                if (t.inner().isEmpty()) pending = t;
                else writeLarge(dir, t, group);
            } else if (pending != null && t.text().matches("[A-Z0-9]{1,8}")) {
                write(dir + "/" + t.text().toLowerCase(Locale.ROOT) + ".svg", pending.svg());
                pending = null;
            }
        }
        if (pending != null) writeLarge(dir, pending, group);
    }

    private void writeLarge(String dir, Token t, String group) throws IOException {
        String name = t.inner().isEmpty() ? singular(group) : t.inner().toLowerCase(Locale.ROOT);
        write(dir + "/" + name + ".svg", t.svg());
    }

    private static final Pattern SILHOUETTE = Pattern.compile("<g fill=\"(#[0-9a-fA-F]{3,8})\">(.*?)</g></svg>", Pattern.DOTALL);
    private static final Pattern FAMILY = Pattern.compile(
            "<g fill=\"(#[0-9a-fA-F]{3,8})\">(.*?)</g><g clip-path=\"url\\(#[^)]+\\)\">(.*?)</g></g></svg>", Pattern.DOTALL);
    private static final Pattern INK = Pattern.compile("(?:fill|stroke)=\"(#[0-9a-fA-F]{3,8})\"");

    /** One family drawing taken apart: the sheet's hue and shapes, the emblem's ink and shapes. */
    record Family(String hue, String sheet, String ink, String emblem) {
        static Family of(String svg) {
            Matcher m = FAMILY.matcher(svg);
            if (!m.find()) return null;
            Matcher ink = INK.matcher(m.group(3));
            return new Family(m.group(1), m.group(2), ink.find() ? ink.group(1) : "", m.group(3));
        }
        /** The emblem as a mask's content: the ink paints it, and the hue, where it is drawn back over the ink, cuts. */
        String emblemShapes() {
            String s = ink.isEmpty() ? emblem : emblem.replace("\"" + ink + "\"", "\"#fff\"");
            return s.replace("\"" + hue + "\"", "\"#000\"");
        }
    }

    /**
     * The families: a card per family, its one drawing (a 16-unit grid) at 48, 24 and 16, its name and the extensions
     * it covers; then every family again at 24 and 16, the dark row and then the light, in the same order. A drawing
     * is a sheet filled with the family's hue and an emblem in ink, clipped to the sheet. The anatomy board names the
     * sheets, one drawing over each name.
     *
     * Writes each family in colour, dark and light; each sheet and each emblem alone, as a mask to bake into a
     * distance field; and {@code families.tsv}, the palette and the extensions, which is all the rest of an icon.
     */
    void families(Path file, Path anatomy, String dir) throws IOException {
        Map<String, String> silhouettes = new LinkedHashMap<>();
        String drawn = null;
        for (Token t : load(anatomy)) {
            if (t.isSvg()) {
                drawn = t.width() == 40 ? t.svg() : null;
            } else if (drawn != null && t.text().matches("[a-z]+")) {
                Matcher m = SILHOUETTE.matcher(drawn);
                if (m.find()) silhouettes.put(m.group(2), t.text());
                drawn = null;
            }
        }

        List<Token> tokens = load(file);
        List<String> names = new ArrayList<>();
        List<String> cards = new ArrayList<>();
        Map<String, String> extensions = new TreeMap<>();
        List<String> card = new ArrayList<>();
        List<String> rows = new ArrayList<>();
        boolean inRows = false;
        for (Token t : tokens) {
            if (t.isSvg()) {
                (inRows ? rows : card).add(t.svg());
            } else if (t.text().startsWith("All families")) {
                inRows = true;
            } else if (!inRows && card.size() == 3) {
                if (!sameDrawing(card.get(0), card.get(1)) || !sameDrawing(card.get(0), card.get(2))) {
                    System.err.println(page + " " + t.text() + ": drawn differently at 48, 24 and 16; kept the 48");
                }
                names.add(slug(t.text()));
                cards.add(card.get(0));
                card.clear();
            } else if (!inRows && card.isEmpty() && !names.isEmpty() && t.text().matches("[a-z0-9]+( [a-z0-9]+)*")
                    // Unknown's line says what it is rather than listing extensions.
                    && !names.getLast().equals("unknown")) {
                extensions.put(names.getLast(), t.text());
            }
        }
        int n = names.size();
        if (rows.size() != 4 * n) {
            System.err.println("skipped " + page + ": " + rows.size() + " drawings in the rows, expected " + 4 * n);
            return;
        }

        StringBuilder tsv = new StringBuilder("family\tsheet\tdark-hue\tdark-ink\tlight-hue\tlight-ink\textensions\n");
        for (int i = 0; i < n; i++) {
            String name = names.get(i);
            String dark24 = rows.get(2 * i), dark16 = rows.get(2 * i + 1);
            String light24 = rows.get(2 * n + 2 * i), light16 = rows.get(2 * n + 2 * i + 1);
            if (!sameDrawing(dark24, cards.get(i)) || !sameDrawing(dark16, cards.get(i))) {
                System.err.println(page + " " + name + ": the dark row is not the card's drawing; kept the card's");
            }
            write(dir + "/dark/" + name + ".svg", cards.get(i));
            writeSmall(dir + "/light", name, light24, light16);

            Family dark = Family.of(cards.get(i)), light = Family.of(light24);
            if (dark == null || light == null) {
                System.err.println(page + " " + name + ": not a sheet and an emblem; no masks or palette");
                continue;
            }
            if (!dark.sheet().equals(light.sheet()) || !dark.emblemShapes().equals(light.emblemShapes())) {
                System.err.println(page + " " + name + ": dark and light differ in more than colour");
            }
            String sheet = silhouettes.get(dark.sheet());
            if (sheet == null) {
                System.err.println(page + " " + name + ": its sheet is none of the anatomy board's; named for the family");
                sheet = name;
            }
            write(dir + "/sheet/" + sheet + ".svg", mask("", "<g fill=\"currentColor\">" + dark.sheet() + "</g>"));
            if (!dark.emblem().isEmpty()) {
                write(dir + "/emblem/" + name + ".svg", mask("<defs><clipPath id=\"sheet\">" + dark.sheet() + "</clipPath>"
                        + "<mask id=\"emblem\" maskUnits=\"userSpaceOnUse\" x=\"0\" y=\"0\" width=\"16\" height=\"16\">"
                        + "<rect width=\"16\" height=\"16\" fill=\"#000\"/>" + dark.emblemShapes() + "</mask></defs>",
                        "<g clip-path=\"url(#sheet)\"><g mask=\"url(#emblem)\"><rect width=\"16\" height=\"16\" fill=\"currentColor\"/></g></g>"));
            }
            tsv.append(String.join("\t", name, sheet, dark.hue(), dark.ink(), light.hue(), light.ink(),
                    extensions.getOrDefault(name, ""))).append('\n');
        }
        put(dir + "/families.tsv", tsv.toString());
    }

    /** A 16-unit drawing in {@code currentColor}, tinted the canvas's ink until whoever draws it says otherwise. */
    private static String mask(String defs, String body) {
        return "<svg width=\"16\" height=\"16\" viewBox=\"0 0 16 16\" xmlns=\"http://www.w3.org/2000/svg\" color=\"#e9ecf2\">"
                + defs + body + "</svg>";
    }

    /**
     * A row per kind (Class, Interface, Record, Enum): the object, the file and the inner definition, large, then at
     * 24, then at 16. Function and Variable have the object alone. Then the build files, each named by the file name
     * printed under it.
     */
    void java(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        String kind = null;
        List<Token> row = new ArrayList<>();
        Token pending = null;
        for (Token t : tokens) {
            if (t.isSvg()) {
                if ("build-files".equals(kind)) pending = t;
                else if (kind != null) row.add(t);
                continue;
            }
            String text = t.text();
            if (text.matches("Class|Interface|Record|Enum|Function|Variable|Build files")) {
                javaRow(dir, kind, row);
                kind = slug(text);
                row.clear();
            } else if (pending != null && text.matches("[\\w-]+\\.(xml|java)")) {
                write(dir + "/" + text.substring(0, text.lastIndexOf('.')) + ".svg", pending.svg());
                pending = null;
            }
        }
        javaRow(dir, kind, row);
    }

    private void javaRow(String dir, String kind, List<Token> row) throws IOException {
        if (kind == null || row.isEmpty()) return;
        String[] variants = row.size() == 9 ? new String[] {"object", "file", "inner"} : new String[] {"object"};
        int n = variants.length;
        if (row.size() != n * 3) {
            System.err.println("skipped " + page + " " + kind + ": " + row.size() + " drawings, expected " + n * 3);
            return;
        }
        for (int v = 0; v < n; v++) {
            String name = n == 1 ? kind : kind + "-" + variants[v];
            write(dir + "/" + name + ".svg", row.get(v).svg());
            writeSmall(dir + "/small", name, row.get(n + v).svg(), row.get(2 * n + v).svg(), row.get(v).svg());
        }
    }

    /**
     * A block per application: its name, what it is, its hue, its file type; then Primary, Window and File in dark,
     * the same three in light, then the primary icon at 48, 32, 24 and 16, kept only where it is drawn differently.
     */
    void apps(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        String app = null;
        List<String> icons = new ArrayList<>();
        Map<Integer, String> sized = new LinkedHashMap<>();
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (!t.isSvg() && t.text().startsWith("hue ") && i >= 2) {
                appBlock(dir, app, icons, sized);
                app = slug(tokens.get(i - 2).text());
                icons.clear();
                sized.clear();
            } else if (t.isSvg() && app != null) {
                if (t.width() == 96) icons.add(t.svg());
                else sized.put(t.width(), t.svg());
            }
        }
        appBlock(dir, app, icons, sized);
    }

    private void appBlock(String dir, String app, List<String> icons, Map<Integer, String> sized) throws IOException {
        if (app == null) return;
        String[] names = {"primary", "window", "file", "primary-light", "window-light", "file-light"};
        if (icons.size() != names.length) {
            System.err.println("skipped " + page + " " + app + ": " + icons.size() + " icons, expected 6");
            return;
        }
        for (int i = 0; i < names.length; i++) write(dir + "/" + app + "/" + names[i] + ".svg", icons.get(i));
        for (Map.Entry<Integer, String> e : sized.entrySet()) {
            if (!sameDrawing(e.getValue(), icons.get(0))) {
                write(dir + "/" + app + "/primary-" + e.getKey() + ".svg", e.getValue());
            }
        }
    }

    /**
     * Candidate window kinds of one application: a letter, the candidate's name, a line on it, then its row of sizes
     * dark (96 first) and the same row light, then a taskbar of other applications' icons beside it, which is skipped.
     * The 96 is the drawing; a smaller one is written only where it was drawn apart, as {@code <name>-<size>}.
     */
    void windowKinds(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        String name = null;
        List<Token> row = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (!t.isSvg() && t.text().matches("[A-Z]") && i + 1 < tokens.size() && !tokens.get(i + 1).isSvg()) {
                windowKind(dir, name, row);
                name = slug(tokens.get(i + 1).text());
                row.clear();
            } else if (!t.isSvg() && t.text().startsWith("taskbar")) {
                windowKind(dir, name, row);
                name = null;
                row.clear();
            } else if (t.isSvg() && name != null) {
                row.add(t);
            }
        }
        windowKind(dir, name, row);
    }

    /**
     * Each application's icon for a hidden window or a background run: a card per application, its name, the file it
     * becomes ({@code <app>/background}), then its row of sizes dark and light as a window kind's; then a taskbar,
     * which is skipped.
     */
    void backgrounds(Path file, String dir) throws IOException {
        List<Token> tokens = load(file);
        String name = null;
        List<Token> row = new ArrayList<>();
        for (Token t : tokens) {
            if (!t.isSvg() && t.text().matches("[a-z0-9-]+/background")) {
                windowKind(dir, name, row);
                name = t.text();
                row.clear();
            } else if (!t.isSvg() && t.text().startsWith("taskbar")) {
                windowKind(dir, name, row);
                name = null;
                row.clear();
            } else if (t.isSvg() && name != null) {
                row.add(t);
            }
        }
        windowKind(dir, name, row);
    }

    private void windowKind(String dir, String name, List<Token> row) throws IOException {
        if (name == null) return;
        if (row.size() != 10 || row.get(0).width() != 96 || row.get(5).width() != 96) {
            System.err.println("skipped " + page + " " + name + ": " + row.size() + " icons, expected 96 to 16 dark and light");
            return;
        }
        for (int half = 0; half < 2; half++) {
            String base = dir + "/" + name + (half == 0 ? "" : "-light");
            write(base + ".svg", row.get(half * 5).svg());
            for (int k = 1; k < 5; k++) {
                Token t = row.get(half * 5 + k);
                if (!sameDrawing(t.svg(), row.get(half * 5).svg())) write(base + "-" + t.width() + ".svg", t.svg());
            }
        }
    }

    // -- writing ----------------------------------------------------------------------------------------------

    /** The 24 and 16 px drawings: one file when they are the same art, two when not, none when it is the large one. */
    private void writeSmall(String dir, String name, String at24, String at16, String... large) throws IOException {
        if (large.length > 0 && sameDrawing(at24, large[0]) && sameDrawing(at16, large[0])) return;
        if (sameDrawing(at24, at16)) {
            write(dir + "/" + name + ".svg", at16);
        } else {
            write(dir + "/" + name + "-24.svg", at24);
            write(dir + "/" + name + "-16.svg", at16);
        }
    }

    private void write(String rel, String svg) throws IOException {
        put(rel, standalone(svg));
    }

    private void put(String rel, String doc) throws IOException {
        if (written.containsKey(rel)) {
            if (!written.get(rel).equals(doc)) System.err.println("two different drawings want " + rel + "; kept the first");
            return;
        }
        written.put(rel, doc);
        Path p = out.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, doc, StandardCharsets.UTF_8);
        System.out.println(rel);
    }

    /** Sized to its viewBox, with the definitions it borrows from elsewhere on the page, one element a line. */
    private String standalone(String svg) {
        String s = svg.replace(" aria-hidden=\"true\"", "");
        Matcher vb = VIEWBOX.matcher(s);
        if (vb.find()) {
            String w = vb.group(1), h = vb.group(2);
            s = s.replaceFirst("(<svg\\b[^>]*?)\\bwidth=\"[0-9.]+\"", "$1width=\"" + w + "\"")
                 .replaceFirst("(<svg\\b[^>]*?)\\bheight=\"[0-9.]+\"", "$1height=\"" + h + "\"");
        }
        StringBuilder borrowed = new StringBuilder();
        List<String> seen = new ArrayList<>();
        borrow(s, borrowed, seen);
        if (!borrowed.isEmpty()) {
            int open = s.indexOf('>') + 1;
            s = s.substring(0, open) + "<defs>" + borrowed + "</defs>" + s.substring(open);
        }
        return s.replace("><", ">\n<") + "\n";
    }

    private void borrow(String s, StringBuilder into, List<String> seen) {
        Matcher m = REF.matcher(s);
        while (m.find()) {
            String id = m.group(1) != null ? m.group(1) : m.group(2);
            if (seen.contains(id) || s.contains("id=\"" + id + "\"")) continue;
            seen.add(id);
            String def = defs.get(id);
            if (def == null) {
                System.err.println(page + ": #" + id + " is used but defined nowhere on the page");
                continue;
            }
            into.append(def);
            borrow(def, into, seen);
        }
    }

    /** A mask drawing with its one colour made {@code currentColor}, so whoever draws it chooses the colour. */
    private static String tintable(String svg) {
        Matcher m = Pattern.compile("<g mask=\"[^\"]*\">\\s*<rect[^>]*fill=\"(#[0-9a-fA-F]{3,8})\"").matcher(svg);
        if (m.find()) {
            String ink = m.group(1);
            return svg.replace("fill=\"" + ink + "\"", "fill=\"currentColor\"")
                      .replaceFirst("<svg\\b", "<svg color=\"" + ink + "\"");
        }
        // A mask drawn without an SVG mask (the keyboard caps: an outline and a symbol on open ground) is strokes and
        // fills in one colour; made tintable only if it is one colour, since a second would be a detail lost.
        Matcher paints = Pattern.compile("(?:fill|stroke)=\"(#[0-9a-fA-F]{3,8})\"").matcher(svg);
        String ink = null;
        while (paints.find()) {
            if (ink == null) ink = paints.group(1);
            else if (!ink.equalsIgnoreCase(paints.group(1))) return svg;
        }
        if (ink == null) return svg;
        return svg.replace("=\"" + ink + "\"", "=\"currentColor\"")
                  .replaceFirst("<svg\\b", "<svg color=\"" + ink + "\"");
    }

    // -- reading ----------------------------------------------------------------------------------------------

    private List<Token> load(Path file) throws IOException {
        page = file.getFileName().toString();
        String html = Files.readString(file, StandardCharsets.UTF_8);
        defs = definitions(html);
        List<Token> tokens = new ArrayList<>();
        Matcher m = SVG.matcher(html);
        int at = 0;
        while (m.find()) {
            texts(html.substring(at, m.start()), tokens);
            tokens.add(new Token(m.group(), null));
            at = m.end();
        }
        texts(html.substring(at), tokens);
        return tokens;
    }

    /** Each run of visible text between tags, entity-decoded. */
    private static void texts(String html, List<Token> into) {
        for (String piece : TAG.split(html)) {
            String t = piece.replace("&amp;", "&").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
                    .replace("&#39;", "'").strip();
            if (!t.isEmpty()) into.add(new Token(null, t));
        }
    }

    /** Every element on the page with an id, whole, by id: what a borrowed reference is filled from. */
    private static Map<String, String> definitions(String html) {
        Map<String, String> defs = new LinkedHashMap<>();
        Matcher m = Pattern.compile("<(linearGradient|radialGradient|mask|clipPath|filter|pattern|symbol)\\b[^>]*\\bid=\"([^\"]+)\"[^>]*?(/>|>.*?</\\1>)",
                Pattern.DOTALL).matcher(html);
        while (m.find()) defs.putIfAbsent(m.group(2), m.group());
        return defs;
    }

    private static boolean sameDrawing(String a, String b) {
        return body(a).equals(body(b));
    }

    /** The drawing without its size, and with its ids numbered in order, so two copies compare equal. */
    private static String body(String svg) {
        String s = svg.replaceFirst("<svg\\b[^>]*>", "");
        Matcher m = ID.matcher(s);
        Map<String, String> renames = new LinkedHashMap<>();
        while (m.find()) renames.putIfAbsent(m.group(1), "i" + renames.size());
        for (Map.Entry<String, String> e : renames.entrySet()) {
            s = s.replace("\"" + e.getKey() + "\"", "\"" + e.getValue() + "\"")
                 .replace("#" + e.getKey() + ")", "#" + e.getValue() + ")")
                 .replace("\"#" + e.getKey() + "\"", "\"#" + e.getValue() + "\"");
        }
        return s;
    }

    private static String slug(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private static String singular(String group) {
        return group.endsWith("s") ? group.substring(0, group.length() - 1) : group;
    }

    private void expectEmpty(List<String> left, Path file) {
        if (!left.isEmpty()) System.err.println(file.getFileName() + ": " + left.size() + " drawings with no name after them");
    }
}
