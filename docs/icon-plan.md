# Icons for everything: the plan

Drafted 2026-10-12, from a survey of vexelray-gui, vexelray-framework (and its template), vex-suite-common, Vex,
Pix, Vexplore, MainFrame, the calculator, the two physics sims and the GUI demo. Not yet approved; nothing is
changed yet.

## 1. What is true today

- **Only 11 icons are drawn as distance fields**, all in vex-suite-common's `MaskIcon` (package-private), made at
  run time by `DistanceField.of` from a `-mask.svg`, through imagelib.
- **`DistanceField` lives in vexelray-codec, which sits above vexelray-gui and framework-api.** The widgets cannot
  use it without a cycle, which is why every framework "icon" is a text glyph (`×`, `+`, `−`, `»`, `›`, `…`) or a
  stack of boxes (the combo chevron is five shrinking bars; minimise and maximise are boxes).
- **The widget API has no icon slot.** `MenuItem.icon`, `MenuSink.item` and `TreeView.Action.of` take a
  `String` glyph; `Button`, `Tabs`, `Modal`, `StatusBar`, `Segment`, `TreeView` rows and `Tooltip` take text only.
  `Rail` takes a caller's `Node`.
- **Three more icon systems exist alongside:** vex-suite-common's stroked `Icons` (close, previous, next, folder,
  background, pin, pinned), Vexplore's `FileIcon` (24 file kinds drawn in code), MainFrame's `Icons` (rasterised
  SVG, tinted; not a field). The calculator draws its gear in code. The sims and the template have none.
- **The art set has no transport, chevron, tick, cut/copy/paste, search, info, question, trash, git or places
  icons**, so most of what follows needs new drawings.

## 2. The proposal

### 2a. Bake the fields at build time, like the fonts

The fonts are baked into an MSDF atlas by `vexelray-msdf-maven-plugin` and committed under `vexelray-text`'s
resources. Do the same for icons:

- A small tool (`vexelray-icons/tools/Bake.java`, or a goal on the msdf plugin) rasterises every `-mask.svg` with
  `DistanceField`'s existing algorithm and packs them into **one single-channel atlas** plus an index, written as a
  raw blob so the runtime needs no PNG or SVG decoder and no imagelib (good for native-image, and for startup).
- The atlas and a generated **`dev.vexelray.gui.icon.Icon`** enum (one constant per icon, `Icon.SAVE`,
  `Icon.CHEVRON_DOWN`...) are committed into a new module **`vexelray-gui-icons`** under vexelray-gui, depending on
  gui-core only. One upload per window; every icon is a region of it, drawn with the existing `Node.field`.
- Two sizes of art bake from the two grids that already exist: `small/` (16-unit, for <= 24 px) and `large/`
  (64-unit, above). The field picks by drawn size, so a 16 px menu icon is the pixel-grid drawing and a 52 px tile
  the detailed one.
- `MaskIcon`, MainFrame's `Icons` and the calculator's gear all go; vex-suite-common's stroked `Icons` and
  Vexplore's `FileIcon` are redrawn as masks and go too. One system.

### 2b. Give the widgets an icon slot

`Icon` (or any `IconSource`) wherever text-only chrome is today:

| Widget | Change |
| --- | --- |
| `TitleBar` | minimise, maximise, restore, close as icons; instruments keep their `Picture` or take an `Icon` |
| `MenuItem` / `MenuSink` / `ContextMenu` | `icon` becomes an `Icon` (the glyph overload kept for a release); a `check` column for toggles |
| `TreeView` | disclosure chevrons; a leading icon per row (`TreeSource.icon(item)`); tick and dash in check boxes; `Action.of(Icon, ...)` |
| `Button` | optional leading icon; icon-only buttons with the label as the accessible name |
| `Tabs` | optional per-tab icon; a close icon on closable tabs, reserved space, never appearing on hover |
| `Modal` / `Modals` / framework `Dialogs` | a severity (`info`, `question`, `caution`, `error`, `success`) with its icon |
| `Select` | chevron, and a tick on the chosen row |
| `Table` | sort chevrons |
| `Breadcrumb` | `chevron-right` separators, `more` overflow, optional root icon |
| `FindBar` | `search`, previous and next, `close` |
| `Popout` / `Rail` / `Inspector` | `pop-out`, `dock`, fold chevrons, `close` |
| `StatusBar` / `Segment` / `Tooltip` | optional leading icon per item |
| new `Spinner` | a `busy` arc turned by the node rotation that landed today |

Built-in menu items get theirs: Cut, Copy, Paste, Expand, Collapse, Close.

### 2c. Each application

| App | Where icons go |
| --- | --- |
| **Template** (`vexel-desktop`) | file-type icons in the navigator and on tabs; Open and Make-root row actions; tab menu (close, close others, close all, reveal, copy path); unsaved-changes dialog severity; status message icons; pom gains `vexelray-gui-icons` |
| **Vex** | all of the template's, plus: Java icons in the status scope and on the preview's figure tiles; `git` and `module` chips; navigator heading toggles `folder` / `folder-open`; "Open in Vexplore" with Vexplore's mark; error and caution on `Ui.alert` |
| **Pix** | viewer tiles redrawn as fields (close, previous, next, backdrop, settings, pin); `open` on the empty prompt; `rotate-left` / `rotate-right` and `fit` tiles for R, Shift+R and double-click; `busy` while reading |
| **Vexplore** | `FileIcon` replaced by the file-types `small/` set as masks; places tree (home, desktop, documents, downloads, music, pictures, videos, drive); git status column (modified, staged, part-staged, added, untracked, ignored, conflict) and `git-branch` in the status bar; row menu (open, view, open-with, terminal-here, move-to, copy-to, archive, trash, bookmark, copy); Rail sections (select, filter, action, destination), mark `×`, undo; empty states |
| **MainFrame** | gear, grip, new, folder moved to fields; new-tab `plus`; `workspace` on saved tiles; tab menu (close, rename); workspace cards (arrow-up, arrow-down, trash, folder-add); settings tabs and rows (fonts, animation, terminal, keyboard); notice banner severity |
| **Calculator** | the code-drawn gear replaced by `settings`; `error` on the error line; settings sections |
| **Rigid / Fluid sims** | transport (`reset`, `play` / `pause` morph, `step`); speed (`slower`, `faster`); `skip-next` for the next scenario; `home` for the orbit; one picture per scenario; tabs (`preferences`, `diagnostics`); sections (`display`, `gauge`, `stability`); `cube` / `plane` and `slice` toggles; `cpu` / `gpu` for "Runs on"; the key list as keyboard and mouse icons beside the keys; and `@VexelApp(icon=)` set, which both lack |
| **GUI demo** | a rail icon per chapter (15), and icons on its sample buttons |

## 3. New art needed

About 110 new masks, each in `small/` and `large/`. Grouped:

- **Window and chrome (12):** window-minimise, window-maximise, window-restore, chevron-up/down/left/right, check,
  check-mixed, more, pop-out, dock
- **Edit (9):** cut, copy, paste, search, find-previous, find-next, select-all, rename, trash
- **Dialog (4):** info, question, success (accept exists), busy
- **Files and places (14):** file, folder, folder-open, folder-add, save-as, close-others, reveal, set-root, home,
  desktop, documents, downloads, music, pictures, videos, drive, usb-drive, network
- **Git (9):** git-branch, git-commit, git-modified, git-staged, git-part-staged, git-added, git-untracked,
  git-ignored, git-conflict
- **Vexplore actions (8):** view, open-with, terminal, move-to, copy-to, archive, bookmark, filter
- **Editor (7):** word-wrap, sidebar, go-to-definition, outline, module, zoom-reset, modified (the unsaved dot)
- **Viewer (5):** backdrop, fit, rotate-left, rotate-right, skip-first / skip-last
- **Transport (9):** play, pause, step, step-back, reset, faster, slower, skip-next, record
- **Sims (20):** home-view, cube, plane, slice, cpu, gpu, gauge, stability, diagnostics, gravity, particles,
  droplet, flame, thermometer, vortex, spring, collision, plus scenario pictures (column, pile, bouncing, dam break,
  oil on water, mercury, Rayleigh-Taylor, convection, boiling, drain and spout)
- **Demo chapters (8 beyond reuse):** text, tree, cards, table, drag, typeset, layout, plot
- **File-type masks (24):** the `small/<kind>` set as masks, for Vexplore and the navigators

The Java icons and file-type icons are colour; see 4b for drawing them as fields without losing it.

## 4. Cool things the fields make cheap

What a field gives for free, beyond any size and any colour. Items marked **(shader)** need a few lines in the
canvas's field shader; the rest work with today's `FieldStyle`.

### 4a. Effects

1. **Morphs.** Two icons' fields blended by `t` are a smooth shape-to-shape morph: play becomes pause, menu becomes
   close, chevron-right becomes chevron-down, lock becomes unlock, mic becomes mic-missing, volume-low becomes
   volume-high. One `Ramp` drives it. **(shader: a second texture region and a mix)**
2. **Outline from the same art.** Cut a band `|d| < w` instead of `d > 0` and every filled icon is also an outline
   icon: outline for off, filled for on, with no second drawing. **(shader: a mode)**
3. **Weight.** Move the cut from 0.5 and the icon grows bolder or lighter: a press darkens and thickens it, a
   disabled one thins. Also free optical sizing: a touch bolder at 12 px. **(shader: one number)**
4. **Glow for live things:** recording, the sim running, the active tab, an unsaved file breathing faintly,
   a terminal with new output while you were away. Works today.
5. **Lift.** The soft shadow grows as a card or a dragged tab is picked up. Works today.
6. **Reveal.** Sweep the cut from far outside to the edge and the icon draws itself in, or dissolves out, for an
   action that has just happened (Saved, Copied). **(shader: one number)**
7. **Progress inside the icon.** A save icon that fills bottom-up while writing; a download arrow that fills; the
   archive box filling while zipping. **(shader: a clip by position or by angle)**
8. **Badges** cut out of the icon, not drawn over it: a count dot on notification, a modified dot on a file, with a
   knockout ring the field makes exactly. **(shader: union of two fields)**
9. **Focus ring from the shape itself:** a ring that follows the icon's outline at a fixed distance, not a box.
   **(shader: the outline band, offset)**
10. **Turning.** The `busy` arc, `settings` while applying, `rotate` on press, the disclosure chevron turning 90°
    as a row opens: node rotation landed today, and a field stays sharp at any angle.

### 4b. Colour icons as layered fields

The colour sets (file types, Java, app marks) are two or three flat colours each. Bake one field per colour layer
and draw them stacked with their own tints: still sharp at any size, the hue still themeable (a light-theme file
icon is the same fields with other tints, so the `-light` drawings become a palette), and the band text on file
icons can come from the MSDF font instead of the SVG.

### 4c. More icons worth having

- **Suite-wide:** command palette, keyboard shortcuts sheet, theme light/dark/auto, fullscreen, split view,
  history (a clock with a back arrow), link, share, help, about, update available, plugin
- **Developer:** run, build (a hammer), test (a flask), debug (a bug), terminal, breakpoint, package, plugin,
  console, log, profiler (a flame graph)
- **Drawing and images:** crop, eyedropper, grid, snap (a magnet), ruler, layers, contrast, histogram, compare
  (a split picture), flip horizontal / vertical
- **Status:** online / offline, battery, warning count, synced, cloud
- **Sims:** collision, spring, wind, viscosity (honey drip), surface tension (a bead), pressure, buoyancy, timer,
  frame budget, energy, momentum
- **App marks as single-colour masks**, so "Open in Vexplore", "Open in Pix", "Open in Vex" and "Open MainFrame
  here" menu items wear the target app's mark in its hue

## 5. Order of work

1. Bake tool and `vexelray-gui-icons`, seeded from the 65 existing masks; `MaskIcon` moved onto it.
2. Draw the window, chrome, edit and dialog sets on the canvas (about 25); widgets get their slots.
3. Template, then Vex (the template's descendant), then Pix and Vexplore, MainFrame, calculator.
4. Transport and sim sets; both sims; the GUI demo.
5. The shader items (morph, outline, weight, reveal, progress) in vexelray-canvas, one at a time, each shown off
   somewhere real: play/pause in the sims, chevrons in trees, outline/filled toggles in the viewer.
6. Layered colour fields for file types and Java.

The art is drawn on the canvas, as the icons README requires, in a new artboard per group beside the existing
ones, extracted by `tools/Extract.java` (which needs a reader for each new artboard).
