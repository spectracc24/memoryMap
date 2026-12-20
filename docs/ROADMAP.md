# Roadmap

**Done in 1.0**: no-login flow, search/GPS/coordinates, OSM-based artistic maps (9 styles, custom colors), 18 templates,
photo editing (zoom/move/rotate/brightness/filters/shapes/captions), text editor, undo/redo, autosaved drafts,
PNG/JPEG/vector PDF export with 14 presets + custom size, layout re-composition per aspect ratio,
share + wallpaper, English/Indonesian, light/dark theme.

**Next**
* Drag-to-move/resize individual elements (photos, text blocks) directly on the canvas, plus pinch-zoom on the map.
* Weather for the memory's date (Open-Meteo, optional and user-triggered - needs a privacy-policy update).
* Bundled open-licence fonts (SIL OFL) for more expressive typography; custom font picker.
* Multipolygon holes (islands in lakes) and filled sea areas from coastlines; building footprints at close zoom.
* Pre-download of a map area for fully offline creation; optional self-hosted / alternative Overpass endpoint setting.
* Export history, batch export of several sizes at once.
* More languages (the string architecture is ready: add `values-xx/strings.xml` and a `<locale>` entry).
* Instrumented UI tests and screenshot tests; Baseline Profile for faster startup.
* Play Store listing assets, in-app review prompt (optional), Android App Bundle (`bundleRelease`).
