# VexelRay art

Every piece of custom art the VexelRay suite draws with, in one place: application icons, file-type icons, the
Java and Maven icons, and the utility icons controls are made of.

**This folder is the master copy, and it is not a repository.** Projects do not reference it. Each one copies what it
uses into its own tree (`src/main/rc/` for an executable's icon, `src/main/resources/` for anything drawn at run
time) and commits that copy. When art changes here, the copies are brought up to date by hand; [Copies](#copies) is the
list of where they are.

## Where it comes from

The art is drawn on the design canvas *VexelRay Suite: Icons & Vex Explorer*,
<https://claude.ai/artifact/GFTSvvGHBJkvuC7EXbFR9k>. The files here are taken off it by `tools/Extract.java`, never
edited by hand, so the canvas is where a drawing changes and a run of the tool is how it gets here.

| Folder | Canvas page | Artboard |
| --- | --- | --- |
| `apps/` | Icons | Suite app icons (`Main`) |
| `apps/vex/terminal/` | Icons | Vex terminal window (`VexTerminal`): the candidates, each dark and light |
| `apps/maistro/` | Icons | Maistro app icon (`Maistro`): its one candidate, dark and light |
| `apps/inspector/` | Icons | VexelRay Inspector app icon (`Inspector`): the three candidates, each dark and light |
| `apps/<app>/background*` | Icons | Background app icons (`Background`): every app's icon for a hidden window or a background run |
| `utility/` | Utility icons | Utility icons, large and small; and large and small: chrome, edit, files, transport; Window and shell (`WindowShell`): window and the carapace shell only; and Keyboard keys (`KeyboardKeys`): the symbol caps |
| `file-types/families/` | File types | File type families (SDF); the sheets' names from How a family icon is built |
| `file-types/{dark,light}/` | File types | File type icons, dark and light (the "Before" row: per-extension) |
| `java/` | Java & Maven | Java and Maven icons, dark and light |
| `marks/` | (an earlier canvas) | the first ten marks, kept as they were |

## Layout

```
apps/<app>/                      calculator, fluid-experiments, mainframe, new-app, pix, rigid-experiments, vex, vexplore
    primary.svg                  the application's icon
    window.svg                   a window of it, where the taskbar shows windows apart from the app
    file.svg                     a file it owns, with the extension in its band
    background.svg               the application while its window is hidden, or running as a background process or
                                 service: the primary icon at 60 %, ringed by a dashed rim in its hue.
                                 background-24.svg and -16.svg have eight heavier dashes instead of twelve
    *-light.svg                  each of those for light taskbars and desktops; the plain ones are for dark
apps/vex/terminal/               Vex's terminal windows, one per candidate on the board: prompt (a live command line),
                                 output-log (output only, as a Run shows), vex-prompt; each with its -light
apps/maistro/                    Maistro's candidates, named by the board: app-in-the-graph; with its -light
apps/inspector/                  the Inspector's: loupe-on-the-works, movement (the one in use), pick-a-part; each with
                                 its -light. Its background icons are drawn round movement
utility/
    large/<name>.svg             64-unit grid, colour: toolbars, 30 px art on a 52 px button
    large/<name>-mask.svg        the same as one solid shape, details knocked out, to be tinted
    small/<name>.svg             16-unit pixel grid, redrawn rather than shrunk: true 16 px, and 32 px at 2x
    small/<name>-mask.svg
file-types/families/             one icon per family of file, 24 of them, on a 16-unit grid for every size
    dark/<family>.svg            a sheet filled with the family's hue, its emblem carved out in ink
    light/<family>.svg           the same with the light palette row
    sheet/<silhouette>.svg       the eight sheets (page, folder, window, box, disc, nut, envelope, calendar), as masks
    emblem/<family>.svg          each family's emblem alone, clipped to its sheet, as a mask (folders has none)
    families.tsv                 per family: its sheet, its dark and light hue and ink, the extensions it covers
file-types/{dark,light}/         the per-extension set from before the families (the canvas's "Before")
    <ext>.svg                    one per extension, 123 of them, plus folder.svg and file.svg (unknown)
    small/<kind>.svg             one per kind of file (documents, images, source-code, ...), for 24 px and under,
                                 where the band drops its text and the file name beside it says the type
java/{dark,light}/
    <kind>-object.svg            class, interface, record, enum: the type itself
    <kind>-file.svg              the .java file that holds it
    <kind>-inner.svg             a type defined inside another
    function.svg, variable.svg   members
    pom.svg, module-info.svg, package-info.svg
marks/                           the first generation: ten marks on a 96 px grid (see below)
sheets/                          contact sheets of each set, to find an icon by sight; made by tools/Sheet.java
tools/                           Extract.java and Sheet.java (the atlases are baked by vexelray-gui's build)
```

Every SVG stands alone: sized to its own `viewBox`, with any gradient, mask or clip it borrowed from elsewhere on the
canvas copied in. Rasterise it at the size you draw it, rather than scaling a bitmap.

**The utility names** are: accept, animation, arrow-down, arrow-left, arrow-right, arrow-up, audio, automation,
bezier, caution, close, decline, decrease, display, edit, error, fonts, grip, increase, keyboard, lock, menu, mic,
mic-missing, mouse, new, notification, open, paint, palette, pan, pin-down, pin-up, preferences, redo, rotate, save,
scale, screenshot, settings, undo, unlock, volume-disconnected, volume-high, volume-low, volume-muted, workspace,
zoom-in, zoom-out; the image filters, filter-nearest, filter-sharp-bilinear, filter-bilinear, filter-gaussian
(the bell read at points), filter-normal (the bell's area over each pixel), filter-bspline, filter-mitchell and
filter-lanczos, with quality-low and quality-high for scaling while moving and at rest; and the waveforms,
wave-sine, wave-chirp, wave-delay, wave-harmonics, wave-lfo and wave-wavelet. The second pair of artboards adds the
window controls (window-minimize, window-maximize, window-restore, pop-out, dock, sidebar, terminal, busy, more), the
chevrons (chevron-up, -down, -left, -right), home and refresh, check, success, check-mixed, plus and minus, the edit
set (cut, copy, paste, search, link, filter), trash, info and question, file, folder, folder-add, save-as and bookmark,
eye and eye-off, and the transport (play, pause, stop, record, step, step-back, faster, slower, skip-next, reset),
then the theme switches (day, night, theme-dark, theme-light) and the title-bar buttons (tb-minimize, tb-maximize,
tb-windowed, tb-exit), and the transforms (rotate-cw, rotate-ccw, mirror-h, mirror-v, skew, orientation-reset). A board of its own, Window and shell, adds window (a program's window) and shell (a tortoise's carapace, the terminal's program), a pair told apart at 16 px; its two other shells are candidates and are not taken off. A board of its own, Keyboard keys, adds the caps a shortcut is shown with, large art only (it stands in at 16 px): key-shift, key-ctrl, key-alt, key-enter, key-insert, key-delete, key-home, key-pageup, key-pagedown, key-printscreen, key-esc and key-space, a symbol on a cap each. A cap that spells its key (the Windows Ctrl and Alt, F1 to F12) is not taken off: its letters would bake in whatever font the build machine has, and a square cap holds a word a few pixels high in a menu. vexelray-gui's `ChordView` draws those caps itself, in the board's proportions (outline, lip, corner) but as wide as the word, in its own font. Each one's group hue is on the canvas: file actions, window and system, notification, capture and media, automation,
navigate and transform, input devices, layout, accept, decline, values, edit, transport.

**A mask is tinted by its `color`.** Its one fill is `currentColor`, and the root carries `color="#e9ecf2"`, the
canvas's ink. To draw it in another colour, change that attribute before rasterising.

**A family icon is two fields and a palette row.** The canvas builds every family from its sheet and its emblem as
distance fields, and two colours per theme from `families.tsv`; hover, focus, selection and height are computed from
the sheet field, so nothing per state is stored. `dark/` and `light/` are those two fields already composed, for a
renderer that draws SVG. The families share sheets, so a sheet is written once, under its own name.

**File-type and file icons print their extension** in IBM Plex Mono. A renderer without that face falls back to
another monospace.

## Refreshing from the canvas

1. Save the canvas's artboards: the Artifact tool's `read` on the canvas, with `paths` naming every artboard
   `Extract.java` reads (the list at the top of its `main`):

   ```
   project/Main.dc.html
   project/UtilityLarge.dc.html       project/UtilitySmall.dc.html
   project/UtilityChromeLarge.dc.html project/UtilityChromeSmall.dc.html
   project/FileTypes.dc.html          project/FileTypesLight.dc.html
   project/FileFamilies.dc.html       project/FileAnatomy.dc.html
   project/JavaIcons.dc.html          project/JavaIconsLight.dc.html
   project/VexTerminal.dc.html        project/Maistro.dc.html
   project/Inspector.dc.html          project/Background.dc.html
   project/WindowShell.dc.html        project/KeyboardKeys.dc.html
   ```

   (FileAnatomy only for the sheets' names.) The other boards (Anatomy, Library, InPlace, UtilityInPlace,
   VexExplorer, RootFlow, FileStates, FileInList, JavaTree) only show the art
   in use and hold nothing to extract. If the canvas has gained an artboard, `project/canvas.json` lists every
   board; a new one wants a line in `Extract.java`, here, and in the table under [Where it comes from](#where-it-comes-from).
   New icons drawn on an existing artboard need nothing more than this run.
2. Extract, from this folder:

   ```
   java tools/Extract.java <the saved project folder> .
   ```

   It prints every file it writes, and on stderr anything it could not name or place. An artboard laid out anew
   wants its reader in `Extract.java` changed to match. `git status` then shows what is new or changed.
3. Remake the sheets that changed (needs imagelib in the local Maven repository). From Git Bash:

   ```
   IL=~/.m2/repository/sibarum/imagelib/imagelib-wrapper/0.1.0-SNAPSHOT/imagelib-wrapper-0.1.0-SNAPSHOT.jar
   java --enable-native-access=ALL-UNNAMED -cp "$IL" tools/Sheet.java utility/small 32 sheets/utility-small.png
   java --enable-native-access=ALL-UNNAMED -cp "$IL" tools/Sheet.java utility/large 48 sheets/utility-large.png
   ```

   The other sheets are `apps 48`, `java/dark 48`, `java/light 48`, `file-types/dark 48`, `file-types/light 48`, and
   `file-types/families/dark`, `light`, `sheet` and `emblem`, each at 48,
   each written to `sheets/` under the folder's name with `/` as `-`.
4. If any mask, sheet or emblem changed or was added, copy it into `vexelray-gui`, where the build bakes it: the
   distance fields, the atlas and the enums are made by `vexelray-gui-icons-maven-plugin` on every build whose art
   changed, and none of them is committed. From Git Bash, here:

   ```
   cp utility/small/*-mask.svg ../vexelray-gui/vexelray-gui-icons/src/main/icons/small/
   cp utility/large/*-mask.svg ../vexelray-gui/vexelray-gui-icons/src/main/icons/large/
   cp -r file-types/families/{families.tsv,sheet,emblem} ../vexelray-gui/vexelray-gui-file-icons/src/main/icons/
   cp -r java/dark java/light ../text-editor-vexel-demo/src/main/icons/java/
   ```

   A new mask becomes a new `Icon` constant (`tb-exit` is `Icon.TB_EXIT`). `FileFamily` carries each family's row of
   `families.tsv` too, its colours and extensions. Build with
   `mvn -pl vexelray-gui-icons-maven-plugin,vexelray-gui-icons,vexelray-gui-file-icons install` in `vexelray-gui`, look at
   `target/vexelray-icons/*.png` in each module (the fields as grey), and commit there too. An icon only one
   application draws does not go into the shared set: it goes into that application's `src/main/icons`, as a set that
   extends `Icon` (`vexelray-gui/vexelray-gui-icons/README.md`, *An application's own icons*).
5. Bring the copies up to date.

## Copies

| Project | Holds | As |
| --- | --- | --- |
| vexelray-gui (icons) | every `utility/{small,large}/*-mask.svg` | `vexelray-gui-icons/src/main/icons/{small,large}/`, as they are here; the build bakes them into the `Icon` enum and its atlas: the shared set every widget and application draws from, as distance fields |
| vexelray-gui (file icons) | `file-types/families/sheet/*.svg`, `emblem/*.svg` and `families.tsv` | `vexelray-gui-file-icons/src/main/icons/`, as they are here; the build bakes them into the `FileSheet` and `FileFamily` enums and their atlas: the shapes as distance fields, and each family's palette row and extensions, which `FileIconView` draws with |
| text-editor-vexel-demo (its own icons) | nothing from here: `make-root`, drawn by hand on the utility grid, not yet on the canvas | `src/main/icons/{small,large}/make-root.svg`, baked by its build into `TextEditorIcon`, a set that extends `Icon` |
| text-editor-vexel-demo (Java icons) | `java/{dark,light}/*.svg` | `src/main/icons/java/{dark,light}/`, as they are here; baked by its build (the plugin's `layered` goal) into `JavaIcon`, one distance field per colour of each drawing, worn by the navigator's rows: `pom.xml`, `module-info.java`, `package-info.java`, and each `.java` file by the kind of type it declares |
| mainframe | `apps/mainframe/*` | `src/main/rc/mainframe[-window\|-file][-light].svg`, and `mainframe.ico` from it |
| Pix | `apps/pix/*` | `src/main/rc/pix*.svg`, `pix.ico` |
| Pix | `file-types/families/dark/{images,vector-graphics,video}.svg` | `src/main/rc/file-<family>.svg`, and `file-<family>.ico` from each: the Explorer icons of the file types it registers |
| vexplore | `apps/vexplore/*` | `src/main/rc/vexplore*.svg`, `vexplore.ico`, `vexplore-window.ico` |
| calculator-vexel-demo | `apps/calculator/*` | `src/main/rc/calculator*.svg`, `calculator.ico`, `calculator-window.ico` |
| text-editor-vexel-demo | `apps/vex/*` | `src/main/rc/vex*.svg`, `editor.ico` |
| vexelray-maistro | `apps/maistro/app-in-the-graph[-light].svg` | `src/main/rc/vexelray-maistro[-light].svg`, and `vexelray-maistro.ico` from the dark one |
| vexelray-inspector | `apps/inspector/movement[-light].svg` | `src/main/rc/vexelray-inspector[-light].svg`, and `vexelray-inspector.ico` from the dark one |
| text-editor-vexel-demo | `apps/vex/terminal/prompt[-light].svg` | `src/main/rc/vex-terminal[-light].svg`, and `vex-terminal.ico` from the dark one: the Explorer icon of the scripts it registers (.sh, .bash, .psd1) |
| text-editor-vexel-demo | `file-types/families/dark/{plain-text,data-and-config,source-code}.svg` | `src/main/rc/file-<family>.svg`, and `file-<family>.ico` from each: the Explorer icons of the file types it registers |
| mainframe | `apps/mainframe/background*.svg` | `src/main/rc/mainframe-background[-light][-24\|-16].svg`, and `mainframe-background.ico` from the dark ones |
| Pix | `apps/pix/background*.svg` | `src/main/rc/pix-background[-light][-24\|-16].svg`, `pix-background.ico` |
| vexplore | `apps/vexplore/background*.svg` | `src/main/rc/vexplore-background[-light][-24\|-16].svg`, `vexplore-background.ico` |
| calculator-vexel-demo | `apps/calculator/background*.svg` | `src/main/rc/calculator-background[-light][-24\|-16].svg`, `calculator-background.ico` |
| text-editor-vexel-demo | `apps/vex/background*.svg` | `src/main/rc/vex-background[-light][-24\|-16].svg`, `editor-background.ico` |
| vexelray-maistro | `apps/maistro/background*.svg` | `src/main/rc/vexelray-maistro-background[-light][-24\|-16].svg`, `vexelray-maistro-background.ico` |
| vexelray-inspector | `apps/inspector/background*.svg` | `src/main/rc/vexelray-inspector-background[-light][-24\|-16].svg`, `vexelray-inspector-background.ico` |
| vexelray-sim-physics | `apps/rigid-experiments/background*.svg` | `vexelray-sim-rigid/vexelray-sim-rigid-demo/src/main/rc/rigid-sim-background[-light][-24\|-16].svg`, `rigid-sim-background.ico` |
| vexelray-sim-physics | `apps/fluid-experiments/background*.svg` | `vexelray-sim-fluid/vexelray-sim-fluid-demo/src/main/rc/fluid-sim-background[-light][-24\|-16].svg`, `fluid-sim-background.ico` |
| vexelray-framework | `apps/new-app/background[-24\|-16].svg` | `vexelray-framework-shell/src/main/resources/dev/vexelray/framework/shell/new-app-background.ico`: what an application that names no icon wears while hidden |
| vexelray-gui (demo) | `marks/vexelray-marks-sheet.png`, `marks/svg/chem.svg` | `vexelray-gui-demo/src/main/resources/demo/marks-sheet.png`, `mark.svg` |
| vexelray-dist (landing page) | `marks/svg/vexelray.svg` | `site/vexelray.svg`, the `site.logo` of `installer-suite.json`: the header and tab icon of <https://sibarum.github.io>, copied there as `img/logo.svg` by the generator |

An application's `.ico` is made from its SVG by `vex-suite-common/tools/Ico.java`; that README says how. A
`-background.ico` is made from three, the -16 and -24 drawings for the small sizes
(`Ico.java <app>-background.svg <app>-background.ico 16=<app>-background-16.svg 24=<app>-background-24.svg`), and is
found by the framework beside the application's icon (`pix-background.ico` beside `pix.ico`): a hidden window wears
it, and so does a background run's notification-area icon while every window is hidden.

## marks/: the first ten

Ten marks on a 96 px grid, from before the suite icons above. Knockouts are SVG masks, so the backdrop shows through
in every context.

- `marks/vexelray-marks-sprite.svg`: a symbol sprite. Inline it once, then `<svg><use href="#a-mainframe"></use></svg>`.
  Marks inherit `currentColor`. It declares a size of zero, so it is for HTML, not for rasterising.
- `marks/svg/<name>.svg`: each mark standalone at 96 px, hue baked in. `vexplore.svg` is Vexplore's mark of that time
  and is not in the sprite or the sheets.
- `marks/vexelray-marks-sheet.png`: 640x256, a 5x2 grid of 128 px cells (the mark in the middle 96 px), and
  `-2x.png` at twice that.

| App | Symbol | Hue | Cell (at 1x) |
| --- | --- | --- | --- |
| VexelRay Designer | `a-vexelray` | #e8edf4 | 0 0 |
| Perfect Curves | `a-curves` | #2fc4d6 | -128 0 |
| Fractals | `a-fractals` | #8a76f2 | -256 0 |
| Fast Motion | `a-motion` | #f0a03a | -384 0 |
| Digitizing | `a-digitizing` | #3fbf86 | -512 0 |
| Prompt | `a-prompt` | #f2705c | 0 -128 |
| Lattice | `a-lattice` | #3d7ff0 | -128 -128 |
| Sculpt | `a-sculpt` | #c8734a | -256 -128 |
| MainFrame | `a-mainframe` | #3fc06a | -384 -128 |
| Chem Lab | `a-chem` | #d956a8 | -512 -128 |
