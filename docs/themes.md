# Add a scene

A scene pairs a day painting with a night painting, two sets of colors and a short completion effect. The picker, first-run strip, daily rotation and render tests all iterate over `World.entries`. The same scene drives Today, Focus, the More banner and the Today widget. In the app, use the palette button on Today to switch between installed scenes. Adding a new scene requires a build.

## Try a seventh scene

Make one edit in [ThemeCatalog.kt](../app/src/main/java/dev/gaurav/tasks/ThemeCatalog.kt). Replace the semicolon after `DUNES` with a comma and add this variant. It reuses existing artwork so it needs no resource changes.

```kotlin
SOLSTICE(
    "solstice",
    "Solstice",
    Scene(Art.dunes_day, Art.dunes_night, Effect.STARS),
    Inks(0xFFF6E9, 0x412519, 0xFFFDF9, 0x823A0B, 0x824218, 0x00605C),
    Inks(0x251612, 0xFFF5E3, 0x3C251F, 0xFFCE84, 0xFFD591, 0x82DCCD),
);
```

The arguments to `Inks` are canvas, text, panel, primary action, link and accent. Use 24-bit RGB. The palette derives dividers, sheets, secondary text, inverse notices and selected states. Pick a primary that supports white text in light mode and the night canvas color in dark mode. The same link color also appears in the opposite mode’s Undo notice.

Choose `STARS`, `SNOW`, `FIREFLIES`, `BUBBLES`, `PETALS` or `EMBERS`. A new drawing behavior belongs in `Effect` and the exhaustive renderer in [Scenery.kt](../app/src/main/java/dev/gaurav/tasks/Scenery.kt).

## Supply new artwork

- Place two opaque WebPs in [drawable-nodpi](../app/src/main/res/drawable-nodpi), named `name_day.webp` and `name_night.webp`. Target a 1236 × 576 pixel banner. Taller images crop vertically. Keep the left third quiet for Today. Place the subject around three quarters across. Check the right-aligned 89 × 68 thumbnail, the landscape crop and the centered launcher crop.
- Save provenance for each file at `docs/artwork/<filename>.webp.json`. Record the prompt in `prompt` for generated art or the source and license in `origin` for licensed artwork. Check the existing [example](artwork/sky_day.webp.json). Only the WebPs ship in the APK.
- In the catalog use `Art.name_day` and `Art.name_night`. Keep the lowercase ID unique and permanent. You can rename the display title in a future release without affecting saved IDs. Unknown IDs fall back to Skyway. Append entries to preserve the order of existing scenes. A rotating selection uses elapsed calendar days and the current catalog size, so adding scenes can change where an existing rotation lands.

## Check the result

```sh
python3 -m unittest tools.test_themes
./gradlew :app:testReleaseUnitTest --tests '*AppearanceTest' --tests '*ThemeTest' --tests '*SceneLegibilityTest'
```

Inspect `app/build/reports/daylight/solstice-light.png` and `solstice-dark.png`. Open Appearance, choose the last tile, switch modes and reopen the app. Check the date, progress text, chips, project names, destructive actions, widget and Undo. Test at the largest size you support. For a full set of completion frames, run the test task with `TASKS_CAPTURE_MOTION=1` and `--rerun`.

The source checks catch branches on individual worlds, new literal component colors, missing artwork and missing credits. JVM tests cover stable backup names, rotation, fallback, the palette and contrast against the rendered artwork at two widths. Android UI tests exercise the picker, secondary screens, activity recreation, widget updates and reduced motion. A passing check cannot judge whether the subject is cropped well.

## Where colors come from

[TasksTheme.kt](../app/src/main/java/dev/gaurav/tasks/TasksTheme.kt) provides the palette through `c` and maps it into Material 3, text selection and app typography. Consume roles such as `c.ink`, `c.muted`, `c.primary`, `c.action`, `c.warning` and `c.danger`. Project colors stay recognizable across themes. Use the paired project symbol and name as well.

System follows Android. Pure black uses night art with a black canvas and darker panels. Turning off artwork keeps the selected colors. Daily rotation uses the planning time zone. Disabling rotation pins the currently displayed scene. The widget refreshes after task or preference changes, on app resume into a new day, and when Android requests an update. Its [periodic refresh](https://developer.android.com/develop/ui/views/appwidgets/advanced) is requested hourly. The launch screen, launcher icon, system pickers, notification layout and widget-picker placeholder have platform or brand styling before a saved scene can load.
