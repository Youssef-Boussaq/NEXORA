---
name: nexora-design-system
description: NEXORA's Material 3 XML design system — color/typography/spacing tokens, shared components, screen patterns, empty/loading/error states. Use before creating or restyling any XML layout, theme, style, drawable, custom view, or screen in NEXORA.
---

# NEXORA Design System (Material 3, XML Views)

## Rules
- Never hard-code colors, dimensions, or text sizes in layouts. Use theme attributes (`?attr/colorPrimary`, `?attr/colorSurfaceContainer`), `@dimen/space_*`, and `TextAppearance.Material3.*` / `TextAppearance.Nexora.*`.
- Every screen must look right in **light and dark** (`values/` + `values-night/`).
- Prefer existing components below over ad-hoc layouts. If a pattern appears twice, make it a component.
- One primary action per screen. Motion 150–250 ms, M3 standard easing, only where it gives feedback.

## Color tokens
| Role | Light | Dark |
|---|---|---|
| colorPrimary (indigo) | `#4F46E5` | `#A5B4FC` |
| colorSecondary (teal) | `#0D9488` | `#5EEAD4` |
| colorTertiary (amber) | `#F59E0B` | `#FCD34D` |
| surfaces | M3 `colorSurface`, `colorSurfaceContainerLow/…/Highest` | generated dark scale |

Semantic custom attrs (declare in `res/values/attrs.xml`, set in theme):
`nxColorIncome` (green 600 / green 300), `nxColorExpense` (red 600 / red 300), `nxColorWarning`, `nxColorSuccess`,
`nxColorPriorityLow` (slate), `nxColorPriorityMedium` (blue), `nxColorPriorityHigh` (amber), `nxColorPriorityUrgent` (red).
Never convey meaning by color alone — pair with icon, sign (+/−) or label.

## Typography
System Roboto via M3 scale. Usage:
- Screen title: `TitleLarge`; section header: `TitleMedium`; card title: `TitleSmall`
- Body: `BodyLarge` / `BodyMedium`; meta text: `BodySmall` + `?attr/colorOnSurfaceVariant`
- Big numbers (balance, ring %): `DisplaySmall` / `HeadlineMedium` with `android:fontFeatureSettings="tnum"`
- Chips/buttons: `LabelLarge`

## Spacing, shape, size
- `space_2xs 4dp · space_xs 8dp · space_sm 12dp · space_md 16dp · space_lg 24dp · space_xl 32dp`
- Screen horizontal padding `space_md`; between cards `space_sm`; inside cards `space_md`.
- Corners: chips 8dp, inputs 12dp, cards 16dp, sheets/FAB/buttons 28dp (via `ShapeAppearance.Nexora.*`).
- Touch targets ≥ 48dp; icons 24dp (Material Symbols Rounded, imported as vector drawables `ic_<name>_24`).

## What exists today
Built: `EmptyStateView`, `StatTileView`, `BarChartView`, `ProgressRingView`, `AmountTextView`, `WeekStripView` (`core/ui/components`), `YearHeatmapView` (53-week habit grid, `feature/habits/ui`), `TodayTasksWidgetProvider` / `TodayHabitsWidgetProvider` (home-screen widgets: plain `nx_widget_*` colours with night variants, because the launcher draws it), `LockScreenView` (PIN pad cover, `feature/security/ui`, style `Widget.Nexora.PinKey`), `ChipUtils` (single-choice chip groups keyed by tag), the priority colour bar (a plain `View` coloured by `TaskUi.priorityColor`), theme tokens in `values/` + `values-night/colors.xml`, `Widget.Nexora.Card`, `Widget.Nexora.ChipGroup`.
Not built (build only when needed): `SectionHeaderView`, line/donut charts. Habit check button and budget rows live in their features.
Gotchas: use `EdgeToEdge.enable(this)` (not `WindowCompat.enableEdgeToEdge`) so status-bar icons contrast with the theme; four stat tiles in one row are too narrow for "Completed" — use a 2×2 grid; `labelVisibilityMode="labeled"` on the bottom bar so every tab has a label.

## Component library (`core/ui/components` + `res/layout/view_*.xml`)
| Component | Use |
|---|---|
| `StatTileView` | Label + big value + optional delta/icon (dashboard, stats) |
| `ProgressRingView` | Circular % (dashboard productivity, habit target) — Canvas |
| `SectionHeaderView` | Title + optional "See all" action |
| `EmptyStateView` | Icon + one sentence + action button |
| `PriorityIndicator` | 4dp left edge color + accessible label |
| `AmountTextView` | Formats `long` minor units with currency, sign and income/expense color |
| `WeekStripView` | 7-day selector (tasks planner, habit week dots) |
| `HabitCheckButton` | Tap-to-complete with fill animation + haptic; ring when target > 1 |
| `BudgetProgressRow` | Category, `LinearProgressIndicator`, "X MAD left"; color shifts at 80% / 100% |
| `BarChartView`, `DonutChartView`, `LineChartView` | Lightweight Canvas charts (no chart library) |

Cards: `MaterialCardView` style `Widget.Nexora.Card` (filled-tonal, 16dp corner, no shadow).
Buttons: Filled = primary action, Tonal = secondary, Text = tertiary. Extended FAB per tab for "create".
Inputs: `TextInputLayout` OutlinedBox, errors via `setError()` (inline), helper text for format hints.
Pickers: `MaterialDatePicker`, `MaterialTimePicker`; quick date chips (Today / Tomorrow / Next week / Pick…).

## Navigation pattern
Bottom nav: Dashboard · Tasks · Habits · Finance. Settings via avatar in Dashboard top bar.
Editors: Task & Habit → full-screen fragment; Transaction → `BottomSheetDialogFragment` (amount first).
Destructive actions → `MaterialAlertDialogBuilder` confirmation naming the item.

## States
- **Loading:** local data is fast — show skeleton only if > 150 ms; never flash a spinner.
- **Empty:** `EmptyStateView` with a call to action specific to the screen ("No tasks today — Plan your day").
- **Error:** validation inline on the field; failed operations → Snackbar with Retry.
- **Success:** Snackbar only when the result isn't visible (e.g. saved from a sheet that closed).

## Module screen recipes
- **Dashboard:** greeting/date → Today ring card → 3 stat tiles (Pending · Overdue · Habits) → Finance card → Up next (3 tasks) → quick actions.
- **Tasks:** WeekStrip + segmented `MaterialButtonToggleGroup` (Today/Upcoming/Overdue/All) → date-grouped list, round checkbox, PriorityIndicator, category chip; filter bottom sheet; active filter chips.
- **Habits:** cards with icon, name, streak, 7 dots, HabitCheckButton; "Due today" then "Not scheduled today"; detail = month heatmap + stat grid + charts.
- **Finance:** month switcher + balance header → tabs Transactions / Budgets / Reports; list grouped by day with daily net.

For chart colors and stat-tile layout decisions, also load the `dataviz` skill.
