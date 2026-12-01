---
name: nexora-phase-workflow
description: Token-efficient step-by-step workflow for implementing one NEXORA roadmap phase or sub-phase (e.g. "Phase 3b Tasks list") in Claude Code — scoping, which skills to load, build/test loop, review, commit, and when to /compact or /clear. Use when the user asks to start, continue, or finish a NEXORA phase or feature.
---

# NEXORA Phase Workflow

## Roadmap (one sub-phase per session)
0 Environment (move project, git, JDK) → 1 Foundation → 2 Design system & navigation → 3 Tasks (3a data · 3b list · 3c editor · 3d reminders · 3e insights + dashboard card) → 4 Habits (4a data · 4b schedule/streak TDD · 4c list · 4d detail · 4e archive + card) → 5 Finance (5a data/money · 5b transactions · 5c summary · 5d budgets/alerts · 5e reports + card) → 6 Dashboard integration → 7 QA → 8 Performance & security → 9 Release.

## Per-session loop
1. **Scope** — state the sub-phase, its deliverables and done-criteria in 3–5 lines. Use plan mode for anything touching > 3 files.
2. **Load only the skills needed**:
   - Any Java/architecture → `nexora-android-conventions`
   - Entities/DAO/SQL → `nexora-room-database`
   - Layouts/components → `nexora-design-system` (+ `dataviz` for charts/stat tiles)
   - Reminders/workers/permissions → `nexora-notifications`
   - Tests → `nexora-testing`
   - Library API questions → context7 MCP (Room, WorkManager, Navigation, Material, AGP 9)
3. **Read narrowly** — open only the files you will change plus their direct interfaces. Use Grep for symbols; never read `build/`, `.gradle/`, `.idea/`.
4. **Implement in small steps** — domain + tests first, then data, then ViewModel, then UI.
5. **Verify** — `./gradlew :app:assembleDebug -q` and `./gradlew :app:testDebugUnitTest --console=plain`; read only error lines. Run on emulator for UI work.
6. **Review** — `nexora-accessibility-review` for screens; `/code-review` at the end of each module; `security-review` for finance/notifications.
7. **Commit** — one commit per sub-phase (`feat(tasks): date-grouped task list with filters`), only after build + tests pass and the user agrees.
8. **Context hygiene** — `/compact` mid-sub-phase if context grows (big logs, many files read); `/clear` after the commit before the next sub-phase. `CLAUDE.md` + git carry context forward.

## Done-criteria template
- Feature works on device in light & dark, rotation-safe.
- Unit tests for new domain logic; DAO tests for new queries.
- No business logic in Fragments; no hard-coded strings/colors/dimens.
- Accessibility checklist passed.
- Build + tests green; committed.

## Guardrails
- Never add Kotlin, Compose, or `-ktx` artifacts.
- Ask before: adding a dependency, changing the DB schema after a release, changing minSdk/targetSdk, editing signing config.
- If a pending architecture decision blocks work, stop and ask instead of guessing.
