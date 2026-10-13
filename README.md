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
| `utility/` | Utility icons | Utility icons, large and small; and large and small: chrome, edit, files, transport |
| `file-types/` | File types | File type icons, dark and light |
| `java/` | Java & Maven | Java and Maven icons, dark and light |
| `marks/` | (an earlier canvas) | the first ten marks, kept as they were |

## Layout

```
apps/<app>/                      calculator, fluid-experiments, mainframe, new-app, pix, rigid-experiments, vex, vexplore
    primary.svg                  the application's icon
    window.svg                   a window of it, where the taskbar shows windows apart from the app
    file.svg                     a file it owns, with the extension in its band
    *-light.svg                  each of those for light taskbars and desktops; the plain ones are for dark
utility/
    large/<name>.svg             64-unit grid, colour: toolbars, 30 px art on a 52 px button
    large/<name>-mask.svg        the same as one solid shape, details knocked out, to be tinted
    small/<name>.svg             16-unit pixel grid, redrawn rather than shrunk: true 16 px, and 32 px at 2x
    small/<name>-mask.svg
file-types/{dark,light}/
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
                                 atlas.png: every mask as the distance field Bake.java made of it
tools/                           Extract.java, Sheet.java and Bake.java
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
tb-windowed, tb-exit). Each one's group hue is on the canvas: file actions, window and system, notification, capture and media, automation,
navigate and transform, input devices, layout, accept, decline, values, edit, transport.

**A mask is tinted by its `color`.** Its one fill is `currentColor`, and the root carries `color="#e9ecf2"`, the
canvas's ink. To draw it in another colour, change that attribute before rasterising.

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
   project/JavaIcons.dc.html          project/JavaIconsLight.dc.html
   ```

   The other boards (Anatomy, Library, InPlace, UtilityInPlace, VexExplorer, RootFlow, JavaTree) only show the art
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

   The other sheets are `apps 48`, `java/dark 48`, `java/light 48`, `file-types/dark 48` and `file-types/light 48`,
   each written to `sheets/` under the folder's name with `/` as `-`.
4. Rebake the icon atlas if any mask changed or was added (needs imagelib and vexelray-canvas in the local Maven
   repository; the class path separator is `;` even from Git Bash, since `java` is a Windows program):

   ```
   VC=~/.m2/repository/dev/vexelray/vexelray-canvas/0.1.0-SNAPSHOT/vexelray-canvas-0.1.0-SNAPSHOT.jar
   java --enable-native-access=ALL-UNNAMED -cp "$(cygpath -w "$IL");$(cygpath -w "$VC")" tools/Bake.java . ../vexelray-gui/vexelray-gui-icons
   ```

   It writes the atlas, the generated `Icon` enum and `AtlasLayout` into `vexelray-gui-icons`, and
   `sheets/atlas.png` here. A new icon becomes a new `Icon` constant (`tb-exit` is `Icon.TB_EXIT`); the ordinals of
   those after it shift, which is expected. Check it still builds with `mvn -pl vexelray-gui-icons install` in
   `vexelray-gui`, and commit there too.
5. Bring the copies up to date.

## Copies

| Project | Holds | As |
| --- | --- | --- |
| vexelray-gui (icons) | every `utility/{small,large}/*-mask.svg`, baked | `vexelray-gui-icons/src/main/resources/dev/vexelray/gui/icons/icons.rgba` and the generated `Icon` enum: the set every widget and application draws from, as distance fields. Rebaked by `tools/Bake.java`, never copied by hand |
| mainframe | `apps/mainframe/*` | `src/main/rc/mainframe[-window\|-file][-light].svg`, and `mainframe.ico` from it |
| mainframe | `utility/small/settings-mask.svg`, `grip-mask.svg`, `new-mask.svg`; `file-types/dark/folder.svg` | `src/main/resources/dev/mainframe/icons/` |
| vex-suite-common | `utility/small/settings-mask.svg`, `quality-low-mask.svg`, `quality-high-mask.svg` and the eight `filter-*-mask.svg` | `src/main/resources/dev/sibarum/suite/view/icons/`: the viewer's Settings tile and menu, in Pix and Vexplore, drawn as distance fields |
| Pix | `apps/pix/*` | `src/main/rc/pix*.svg`, `pix.ico` |
| vexplore | `apps/vexplore/*` | `src/main/rc/vexplore*.svg`, `vexplore.ico`, `vexplore-window.ico` |
| calculator-vexel-demo | `apps/calculator/*` | `src/main/rc/calculator*.svg`, `calculator.ico`, `calculator-window.ico` |
| text-editor-vexel-demo | `apps/vex/*` | `src/main/rc/vex*.svg`, `editor.ico` |
| vexelray-gui (demo) | `marks/vexelray-marks-sheet.png`, `marks/svg/chem.svg` | `vexelray-gui-demo/src/main/resources/demo/marks-sheet.png`, `mark.svg` |

An application's `.ico` is made from its SVG by `vex-suite-common/tools/Ico.java`; that README says how.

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
