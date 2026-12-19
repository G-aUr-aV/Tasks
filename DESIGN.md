---
name: "Tasks for Android · Little Worlds"
description: "A painted day, a moving constellation and a quiet list."
colors:
  base: "#F5F7FF"
  ink: "#142448"
  panel: "#FFFFFF"
  primary: "#3147AA"
  on-primary: "#FFFFFF"
  action: "#27439D"
  accent: "#8B4106"
  muted: "#475573"
  soft: "#EBEFF8"
  strong: "#F3F4F6"
  selected: "#DAE1F6"
  success: "#006047"
  warning: "#963023"
  danger: "#A31836"
  on-danger: "#FFFFFF"
  base-night: "#101329"
  ink-night: "#F8F8FF"
  panel-night: "#1D2340"
  primary-night: "#FFCA79"
  action-night: "#ADC8FF"
  accent-night: "#C3AAFF"
  muted-night: "#B8BBCA"
  selected-night: "#2F2D39"
  success-night: "#79E7C0"
  warning-night: "#FFAEA2"
  danger-night: "#FFA3AF"
  project-amber-night: "#FFBF71"
  black: "#000000"
typography:
  display: { fontFamily: "Geist", fontSize: "44px", fontWeight: 700, lineHeight: "52px", letterSpacing: "-1.5px" }
  headline: { fontFamily: "Geist", fontSize: "37px", fontWeight: 700, lineHeight: "45px", letterSpacing: "-1.5px" }
  focus: { fontFamily: "Geist", fontSize: "28px", fontWeight: 700, lineHeight: "35px", letterSpacing: "-0.7px" }
  section: { fontFamily: "Geist", fontSize: "23px", fontWeight: 700, lineHeight: "31px", letterSpacing: "-0.7px" }
  title: { fontFamily: "Geist", fontSize: "17px", fontWeight: 600, lineHeight: "23px", letterSpacing: "-0.3px" }
  field: { fontFamily: "Geist", fontSize: "17px", fontWeight: 500, lineHeight: "23px", letterSpacing: "-0.3px" }
  entry: { fontFamily: "Geist", fontSize: "16px", fontWeight: 500, lineHeight: "21px", letterSpacing: "-0.3px" }
  body: { fontFamily: "Geist", fontSize: "15px", fontWeight: 400, lineHeight: "22px", letterSpacing: "0px" }
  button: { fontFamily: "Geist", fontSize: "15px", fontWeight: 600, lineHeight: "20px", letterSpacing: "0px" }
  progress: { fontFamily: "Geist", fontSize: "15px", fontWeight: 600, lineHeight: "22px", letterSpacing: "0px" }
  label: { fontFamily: "Geist", fontSize: "13px", fontWeight: 500, lineHeight: "19px", letterSpacing: "0px" }
  chip: { fontFamily: "Geist", fontSize: "13px", fontWeight: 500, lineHeight: "17px", letterSpacing: "0px" }
  dock: { fontFamily: "Geist", fontSize: "12px", fontWeight: 600, lineHeight: "16px", letterSpacing: "0px" }
rounded:
  selection: "6px"
  link: "10px"
  chip: "12px"
  tab: "14px"
  control: "16px"
  composer: "17px"
  panel: "18px"
  panorama: "20px"
spacing:
  icon-gap: "4px"
  inline: "8px"
  group: "12px"
  gutter: "16px"
  heading: "22px"
  target: "48px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.button}"
    rounded: "{rounded.control}"
    padding: "10px 16px"
  button-soft:
    backgroundColor: "{colors.soft}"
    textColor: "{colors.action}"
    typography: "{typography.button}"
    rounded: "{rounded.control}"
    padding: "10px 16px"
  button-danger:
    backgroundColor: "{colors.danger}"
    textColor: "{colors.on-danger}"
    typography: "{typography.button}"
    rounded: "{rounded.control}"
    padding: "10px 16px"
  field:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    typography: "{typography.field}"
    rounded: "{rounded.control}"
  composer-night:
    backgroundColor: "{colors.panel-night}"
    textColor: "{colors.ink-night}"
    typography: "{typography.entry}"
    rounded: "{rounded.composer}"
  chip-applied:
    backgroundColor: "{colors.soft}"
    textColor: "{colors.action}"
    typography: "{typography.chip}"
    rounded: "{rounded.chip}"
    padding: "6px 10px"
  dock-night:
    backgroundColor: "{colors.base-night}"
    textColor: "{colors.muted-night}"
    typography: "{typography.dock}"
    padding: "0px 6px"
  panel:
    backgroundColor: "{colors.panel}"
    textColor: "{colors.ink}"
    rounded: "{rounded.panel}"
  task-night:
    textColor: "{colors.ink-night}"
    typography: "{typography.title}"
    padding: "0px 6px 0px 10px"
  progress-night:
    textColor: "{colors.primary-night}"
    typography: "{typography.progress}"
    rounded: "{rounded.link}"
---

# Design System: Tasks for Android

## Overview

**Creative North Star: "Little Worlds"**

A whale carries a lit cottage through the clouds in Skyway. The date and the day's progress sit in the quiet space to its left. Completing a task moves the star along a short path and brings the next title into view.

Below the painting, the list settles into a single column. A circle, a title and a narrow line of details give each task the same reading order. The composer stays within reach as the list scrolls.

**Key Characteristics**

- Paired day and night paintings with room for live text.
- One constellation backed by an exact count.
- Flat task rows with separate controls for completion, details and actions.

## Colors

The tokens sample Skyway in daylight and at night. [ThemeCatalog.kt](app/src/main/java/dev/gaurav/tasks/ThemeCatalog.kt) defines all six scenes and derives the supporting tones. Use the current palette through `c` in Compose.

| Role | Day / night in Skyway | Use |
| --- | --- | --- |
| Primary | Indigo / honey gold | Progress, selected navigation and primary fills. Use `onPrimary` inside a fill. |
| Action | Deep blue / periwinkle | Links, focused borders and icons. Undo uses the opposite mode's link on an inverse notice. |
| Accent | Burnt orange / lilac | Priority stars and labels. |
| Base, panel, ink | Porcelain, white and navy / midnight, slate and frost | Canvas, grouped surfaces and titles. Muted ink carries secondary detail. |
| State | Green, rust and red / mint, salmon and rose | Success marks completed work. Warning flags a date conflict. Danger marks destructive actions. |

**The Project Color Rule.** Keep the project's hue stable across scenes and pair its symbol with its name.

Pure black uses night art, a black base and darker panels. Switching off artwork preserves the scene's palette. The [scene guide](docs/themes.md) covers artwork, catalog entries and contrast checks.

## Typography

[TasksTheme.kt](app/src/main/java/dev/gaurav/tasks/TasksTheme.kt) bundles Geist in four weights. The preview tokens use pixels at 1×. In Android use sp for type and tracking, dp for geometry. The app multiplies the device font scale by the reading preference.

Today takes the largest cut. Page headings step down to 37 sp, the current task in Focus to 28 sp and the list heading to 23 sp. Task titles use semibold, metadata uses medium and longer explanations use regular. Label and chip text share a size with different line heights.

**The Title Rule.** Let a task title wrap. Flow its metadata onto another line when space runs out.

## Layout

- Center the workspace inside the system insets. Cap the content column at 620 dp. At 600 dp wide and 260 dp tall or more, a scrollable 116 dp rail takes over from the bottom dock. Opening the keyboard hides the bottom dock.
- In Today, align dividers with the text at 62 dp. Start the heading at 22 dp and inset the composer by 16 dp. Below 360 dp wide or above 1.22× text, the compact composer inset is 10 dp.
- The painted header uses width divided by 2.145, bounded to 156–258 dp for its minimum height. Above 1.45× text, give the space to the date and count. Below 470 dp window height, use a 226 × 108 dp end inset only when the column is at least 490 dp wide and text is at most 1.18×.
- Calendar cells get at least 48 dp. On narrow screens the weekday headings and dates scroll together and a short bar shows the visible range.

## Elevation & Depth

The panorama fades into the base along its lower edge. A second wash extends behind the date and count as the type grows. Grouped settings use a panel tone. The selected segment in `Tabs` casts a small shadow (2 dp).

**The List Rule.** Keep everyday rows flat. Use inset dividers to separate tasks and reserve a filled row for selection.

## Shapes

Completion uses a 24 dp circle with a 2 dp stroke in a 48 × 56 dp target. Multi-select switches to a square with 6 dp corners. Chips and the composer plus share a 12 dp radius. Fields, notices and action buttons use 16 dp, with a little more room on the composer, panels and inset panoramas.

## Components

- **Day and progress.** The date and count open planning. The full header draws six to ten points over 156 × 32 dp. Outside that count range the star travels proportionally. An empty day shows “My week”. Progress takes 440 ms. A higher count or changed painting triggers one 1,140 ms burst. Reduce motion snaps the path, skips the burst and removes row animation.
- **Task and Undo.** A completed task gets a check and a struck title. The inverse notice has its own space above entry. Allow Android to extend the timeout for accessibility.
- **Actions and fields.** Use a solid fill for the main action, soft fill for alternatives and danger for destructive confirmation. Disabled actions use strong fill and muted text. An outlined field changes from a translucent muted border to the action color on focus.
- **Composer and chips.** A 56 dp minimum entry row expands on focus or a changed draft. Focus adds a 1.5 dp outline. Offer suggestions as links. Highlight the destination chip after acceptance and keep Undo suggestion available.
- **Panels and navigation.** Group related settings in a panel. Mark the selected scene with a border and check. The dock marks the active icon with a tinted oval. Above 1.6× text, retain accessible names while hiding captions.
- **Widget.** Center-crop the scene and reuse the count and path. The body opens Today and the plus opens capture. Task titles and notes stay inside the app.

## Do's and Don'ts

### Do

- Do keep the subject on the right and protect the text with a wash of the canvas color.
- Do check the same day at normal and large text sizes, with artwork on and off.
- Do preserve a 48 dp touch target around small icons and chips.

### Don't

- Don't hard-code Skyway colors in a component.
- Don't rely on the number of stars to communicate the number of tasks.
- Don't let an Undo notice cover the composer or the Focus actions.
