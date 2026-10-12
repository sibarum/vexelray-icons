import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        x.java(in.resolve("JavaIcons.dc.html"), "java/dark");
        x.java(in.resolve("JavaIconsLight.dc.html"), "java/light");
        x.apps(in.resolve("Main.dc.html"), "apps");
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
        String doc = standalone(svg);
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
        if (!m.find()) return svg;
        String ink = m.group(1);
        return svg.replace("fill=\"" + ink + "\"", "fill=\"currentColor\"")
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
