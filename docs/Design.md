# Little Worlds on Android

Start with the current [design system](../DESIGN.md) and the [scene recipe](themes.md). [Today](screenshots/night.png), [Appearance](screenshots/gallery.png), [Focus](screenshots/focus.png) and [Planner](screenshots/planner.png) are native Android UI test renders.

## How to compare the same day

Open the release UI test captures in `app/build/reports/daylight`. For the 412 × 892 dp fixture the planning clock reads Monday 14 December 2026 at 19:30 in Asia/Kolkata. The images omit system bars. The ten tasks are fictional. A modal sheet or dialog capture shows its own window.

Compare `night.png` with `completed.png`. Completing the first task should move the star from three to four, place the next task at the head of the list, and expose Undo without obscuring the input. Undo restores the original count. Check the matching light view, the 320 dp large-text fixture, landscape and tablet. Capture instructions and test commands are in [development](development.md).

## References

[Daily Reminders](https://github.com/G-aUr-aV/daily-reminders) and [expense-tracker](https://github.com/G-aUr-aV/expense-tracker) informed the illustrated scenes and the decision to keep quick entry close. The date offer takes inspiration from [Todoist Quick Add](https://www.todoist.com/help/todoist/features/use-task-quick-add-in-todoist-va4Lhpzz). Here a tap is required before any words are removed. Planning and deadlines stay separate, a distinction also explored by [Things](https://culturedcode.com/things/support/articles/4001304/).

## Earlier design

The original [Daylight design](https://www.figma.com/design/wDV3wRSmxRiW2QElcv5Ry5) documents version 1.0. The old name survives in database, portable backup, Google list and test-output identifiers for compatibility. Keep the license notices for [Todo](Todo-LICENSE), [Geist](OFL-Geist.txt) and [Lucide](Lucide-LICENSE).
