---
name: nexora-accessibility-review
description: Accessibility and UX quality checklist for NEXORA XML screens — TalkBack labels, touch targets, contrast, font scaling, color-independent meaning, focus order, and state announcements. Use when finishing any NEXORA screen or component, or when asked to review UI quality or accessibility.
---

# NEXORA Accessibility & UX Review

Run this checklist on every new or changed screen before committing. Report findings as a short table: issue · file:line · fix.

## Content & labels
- [ ] Every `ImageView`/`ImageButton`/icon-only button has `android:contentDescription` from `strings.xml` (decorative images: `@null` + `importantForAccessibility="no"`).
- [ ] Inputs use `TextInputLayout` `hint` (not a separate TextView label); errors set via `setError()` so TalkBack reads them.
- [ ] List rows read as one sentence: group with `android:screenReaderFocusable="true"` on the row and a composed `contentDescription` (e.g. "Buy groceries, high priority, due today 18:00, not completed").
- [ ] Custom views (`ProgressRingView`, charts, `HabitCheckButton`) expose meaning via `contentDescription` / `AccessibilityNodeInfo` (role, state, value) — charts also offer a text summary.
- [ ] State changes are announced: completing a task/habit uses `stateDescription` (API 30+) or `announceForAccessibility` fallback.

## Visual
- [ ] Text contrast ≥ 4.5:1 (≥ 3:1 for large text and icons) in **both** light and dark themes.
- [ ] Meaning never by color alone: priority has label/icon, amounts have +/− sign, budget states have text ("Over budget").
- [ ] Layout survives **200% font scale** and display size "Largest": no clipped text, use `wrap_content` heights, `minHeight` not fixed heights, allow 2 lines for titles.
- [ ] Touch targets ≥ 48×48dp (`minWidth`/`minHeight` or `TouchDelegate`); ≥ 8dp between adjacent targets.
- [ ] RTL-safe: use `start`/`end`, not `left`/`right` (`supportsRtl` is on).

## Interaction
- [ ] Logical focus order (top→bottom, primary action reachable); check with keyboard/Switch Access.
- [ ] Swipe actions have a non-gesture alternative (overflow menu / accessibility custom action via `ViewCompat.addAccessibilityAction`).
- [ ] Destructive actions confirm and name the item; undo where appropriate.
- [ ] Animations respect "Remove animations" (check `Settings.Global.ANIMATOR_DURATION_SCALE` == 0 → skip).
- [ ] Empty, loading and error states exist and are understandable without visuals.

## UX quality
- [ ] One clear primary action; consistent placement with other modules.
- [ ] Numbers formatted consistently (MAD format from `MoneyFormatter`, dates from `DateFormats`).
- [ ] Keyboard type matches field (`numberDecimal` for amounts), IME action moves to next field / submits.
- [ ] Rotation and process death keep entered form data (ViewModel + `SavedStateHandle` for editors).

## Tools
- Android Studio Layout Inspector + Accessibility Scanner app on device.
- Espresso: `AccessibilityChecks.enable()` (espresso-accessibility) in UI tests.
