# Release Notes

## dev12 — Palette icon from `ic_lienzo.zip`

- Replaced the launcher icon with the new design supplied in `ic_lienzo.zip`: a white artist's palette with
  four paint wells on a blue gradient tile with a long shadow.
- The rounded-square artwork is mapped to the central 72dp visible area of the adaptive icon so the palette
  keeps its original proportions; the outer ring of the 108dp layer is filled by extending edge colours.
- Provided a white palette silhouette as the monochrome layer for Android 13+ themed icons, plus legacy
  square (`ic_lienzo.png` as shipped) and circular icons in all five density buckets.
- Application ID and signing key are unchanged from dev11, so this is an in-place upgrade that keeps the saved
  palette.

## dev11 — New Lienzo wordmark icon

- App icon replaced with the Lienzo brand logo: a blue `L` monogram with the white `ienzo` wordmark on a pure
  black ground.
- Regenerated every adaptive-icon layer from `icon-src/logo-app-lienzo.png`: background is solid black,
  foreground carries the brand mark at 66% of the 108dp canvas, and a white monochrome layer is provided for
  Android 13+ themed icons.
- Legacy square and round PNG icons were regenerated for all five density buckets.
- Application ID and signing key are unchanged from dev10 (`cc.moonlink.lienzo`, debug keystore), so this build
  installs as an in-place upgrade and keeps the saved palette.

## dev10 — New application ID and version scheme

- Application ID and Kotlin namespace changed from `com.lienzo.palette` to **`cc.moonlink.lienzo`**; the whole
  source tree was moved accordingly, together with the ProGuard keep rule.
- Version metadata now follows the dev convention: `versionCode` equals the magic number (10) and `versionName`
  is `dev10`.
- Installing this build does not upgrade the previous package: uninstall the old one first, since local palette
  data lives in the old package's private storage.
- Build tooling note: the project now resolves the Android SDK at `Q:\android-sdk` and Gradle 8.9 at
  `Q:\Gradle\8.9` (both configurable through `local.properties`).

## build9 — Typography reset & gamut hints

### Sans-serif item names
- Color names in the list and tile views are back to the system sans-serif face (serif styling is now reserved
  for the splash wordmark only), keeping the dense rows cleaner.

### Out-of-gamut indicators
- Added a lightweight gamut check (`data/GamutCheck.kt`) that annotates a definition in **light, small type**
  when the color falls outside the representable range of that space:
  - **CMYK** — total ink coverage above the usual 300% print limit, or sRGB primaries that sit outside the
    standard coated print gamut (conservative approximation).
  - **NCS** — blackness beyond the approximate representable limit (S 90).
  - **sRGB** — chromaticity outside the sRGB triangle.
- When adding a color from a wide-gamut input (LAB, NCS, or out-of-range HSL/HSV/CMYK/RGB numbers), the preview
  now warns that the value was clipped to the nearest displayable sRGB color; the note is stored with the color
  and shown on its detail page.

## build8 — Icon & layout polish

### New app icon
- Replaced the provisional "Ln" vector wordmark with the final serif **L** mark: black serif letterform on a warm
  off-white ground with a small red accent square.
- Shipped as a proper **adaptive icon** (background / foreground / monochrome layers) in all five density buckets,
  so it renders correctly under circular, squircle and rounded-rect launcher masks.
- Added a **monochrome layer** for Android 13+ themed icons.
- Legacy `ic_launcher.png` / `ic_launcher_round.png` bitmaps are still generated as a fallback.
- Icon assets are reproducible: `icon-src/make_icons.py` derives every layer from the master artwork.

### Collapsible layout controls
- The column/row sliders in tile mode are now behind a collapsible header bar
  (`⚙ Layout  2 columns × 2 rows  ⌄`), animated with `AnimatedVisibility`.
- The expanded/collapsed state is remembered across launches.

## build7 — Appearance settings

### Color-filled list rows are now optional
- "Use the color as the list row background" moved from a fixed behavior into **⋮ → Appearance**.
- Enabled (default): the whole row is painted with the swatch color and text/icons automatically switch to
  whichever of black or white has the higher WCAG contrast ratio.
- Disabled: rows fall back to the standard card surface with a color swatch on the left.

### Typography & density
- Color names are rendered in a **serif** face, matching the wordmark's editorial tone.
- In tile mode, numeric previews (hex on the swatch, RGB line under the name) are hidden at
  **4+ columns** so narrow tiles stay legible.

## build4 — High refresh rate support

### Display refresh-rate lock
- The app now explicitly claims the best display mode for its window instead of relying on the system default,
  which is what kept it pinned at 60 Hz on OEM builds that gate third-party apps.
- Implementation: picks the highest-refresh-rate `Display.Mode` that matches the current resolution (avoiding a
  resolution/DPR change), then declares it through `preferredDisplayModeId` + `preferredRefreshRate`, plus the
  Android 15 touch-boost / power-savings hints when available.
- The claim is re-applied on `onResume` and on window focus, because aggressive battery policies drop the window
  back to 60 Hz after backgrounding or screen-off.

### Live FPS meter
- **⋮ → Display refresh rate** shows the panel's peak rate, the number of display modes, the rate currently
  requested, and a **measured FPS** readout sampled from `Choreographer` VSync callbacks.
- The meter makes it verifiable whether high refresh is actually active, and the dialog explains the
  OEM whitelist / "adaptive refresh rate" switches to check when it is not.
- Toggleable per user preference, persisted across launches.

## Fixed along the way

- **Blue flash during navigation**: the activity used to keep the splash window background for its whole lifetime,
  so every transition exposed a Rhine-blue backdrop. The theme is now switched to the neutral surface theme in
  `onCreate`, while the cold-start first frame still shows Rhine blue.
- **Animation speed control**: navigation transitions are scaled by a 0.5×–2.0× user setting.
- **Theme**: UI highlight colors now follow the system (Material You dynamic color on Android 12+); the splash
  screen intentionally keeps its fixed Rhine blue.
