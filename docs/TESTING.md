# Testing

## Automated (runs in GitHub Actions on every push)

* `./gradlew testDebugUnitTest` runs JVM unit tests:
  * `ProjectJsonTest` - save/load round trip of every project field.
  * `LayoutEngineTest` - for 7 canvas sizes x 3 arrangements x 6 shapes, every element stays inside the canvas;
    square/wide canvases switch to the side-by-side layout.
  * `MapDataTest` - binary map cache round trip, coverage rules, Overpass JSON parsing, ring joining, query format.
* `./gradlew lintDebug` runs Android Lint (reports are uploaded as an artifact; it does not fail the build).

## Manual test checklist (on a real phone)

1. Fresh install: onboarding appears once; no login anywhere.
2. Create a Memory: search "Ubud", pick a result, drag the map, change zoom, Continue.
3. Deny location when tapping "My location": a friendly message appears; search and coordinates still work.
4. Editor: switch templates (18); change map style and colors; add 1, 3 and 6 photos; try Polaroid and Circle shapes;
   edit title, story, quote, dates; Undo/Redo; the preview updates.
5. Turn on airplane mode: editing and exporting an already-loaded memory still works; loading a new area shows the offline message with Retry.
6. Export: PNG, JPEG and PDF at Instagram Story, 4K and A4. Open the files; check the PDF text is selectable/sharp.
7. Share and "Wallpaper" open the Android chooser.
8. Close the app completely and reopen it: drafts remain, thumbnails show; rename, duplicate and delete work.
9. Settings: switch to Bahasa Indonesia and back; switch dark theme; "Delete all my data" empties the home screen.
10. Rotate the device and background/foreground the app during an export: no crash.

## Known gaps in testing

No instrumented (on-device) UI tests are included yet; see ROADMAP.md.
