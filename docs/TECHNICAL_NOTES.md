# Technical decisions and risks

## Stack
Kotlin 2.0, Jetpack Compose (Material 3), single-activity + Navigation Compose, ViewModels with Compose state,
file-based JSON persistence (`org.json`), no KSP/kapt/Room (fewer moving parts for a no-IDE build), no image-loading library.
Gradle 8.9, AGP 8.7.3, compileSdk/targetSdk 35, minSdk 26.

## Maps: why not MapLibre/Leaflet + public tiles?
* The OSM Foundation's public tile servers are not a production service for apps (strict usage policy; heavy use can be blocked).
* Commercial tile APIs need keys/billing, which the brief rules out.
* An interactive slippy map is also the wrong tool: the goal is a *stylised picture*, drawn at any export resolution.

**Chosen approach:** download vector features (roads, water, parks, coastline) from the **Overpass API** for the chosen area
(light, user-triggered requests; two public endpoints with fallback), cache them inside the project (`map.bin`),
and draw them ourselves with Android `Canvas`. Benefits: unlimited artistic styles, crisp output at 4K/A3, true vector PDF,
offline editing after the first load, tiny privacy footprint (only the area bounding box leaves the device).
Place search uses **Nominatim** (explicit search button only, >= 1.1 s between calls, identifying User-Agent).
Attribution "(c) OpenStreetMap contributors" is drawn on the artwork by default (ODbL).

## Rendering
One renderer (`ArtworkRenderer`) draws the preview, template thumbnails, PNG/JPEG and the PDF. `LayoutEngine` computes
placement from the canvas aspect ratio (tall = stacked, square/wide = side-by-side), so exports are re-composed, not stretched.
Raster output masks shapes with an anti-aliased layer; PDF uses vector clip paths.

## Known risks / limitations
* **The project could not be compiled in the authoring environment** (no access to Google/Maven repositories). The first
  GitHub Actions run is the first real compile; see README "If the build fails".
* Overpass servers are volunteer-run: they can be slow or rate-limit. The app retries a backup server and shows a Retry button.
  Very dense cities at wide zoom can produce large downloads (the app thins road classes with area size and caps zoom-out at 15 km radius).
* Seas: only mapped water polygons are filled; plain coastlines are drawn as lines. Lakes with islands are filled solid (no holes yet).
* Fonts are the device's system fonts, so appearance varies slightly between phone brands.
* Photos: max 6 per memory, stored as JPEG (max 3000 px). Orphaned photo files are removed only when the memory is deleted.
* `android:allowBackup="false"`: drafts are not restored when moving to a new phone (a privacy choice; can be changed).
