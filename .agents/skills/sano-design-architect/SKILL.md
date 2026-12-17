---
name: sano-design-architect
description: >-
  Principal Mobile UI and Visual Design Architect for Sano. Use when designing
  screens, visual assets, icons, illustrations, button hierarchies, and clinical
  or habit data visualizations in Jetpack Compose or interactive mockups.
---

# Sano Design Architect Skill

Enforce calm, tactile, clinical-grade craft across every screen, visual asset, button, and data card. Avoid generic AI gradient cards, dense tables, wireframe stroke boxes, and emoji headers.

## 1. Visual Assets & Illustration System
- **No emojis in UI chrome, cards, tiles, or buttons.**
- Pair crisp custom vector marks (custom Jetpack Compose `Canvas` artwork or imported multi-path `ImageVector` / Drawable assets) with subtle organic ambient backdrops.
- Dedicated illustration motifs:
  - **Onboarding Welcome:** Layered abstract botanical-wave & pulse crest inside a serene framed hero container.
  - **Empty States (Medications, Lab Panels, Period Cycle, Reports):** Calm tonal spot illustrations (not bare 1-color circular badges).
  - **Dayparts (Morning / Afternoon / Evening / Night):** Distinct horizon-arc celestial marks with warm-amber, daylight-sage, twilight-indigo, and deep-slate tones.

## 2. Tactile Button & Control Hierarchy
Every screen must use a strict 3-tier control hierarchy so users always know primary vs secondary actions:
- **Tier 1 — Primary Action (`52dp–56dp` Stadium/Squircle Button):** High-contrast solid accent fill, subtle inner highlight/elevation, crisp label + icon with `8dp` gap; never full-width unless it is a sheet submit action or focused hero CTA.
- **Tier 2 — Contextual Split / Tonal Pill (`40dp–44dp` Soft Surface Button):** Tinted surface fill (`primaryContainer` or `surfaceContainerHigh`), hairline stroke (`outlineVariant`), used for `Start Fast`, `Log Today`, `Mark Taken`, `Filter`.
- **Tier 3 — Compact Inline Icon/Text Trigger:** Clear hit target (`>= 48dp` touch area) with subtle pressed state feedback (`animateFloatAsState` scale `0.97f` + haptic tap).
- **Dose & Habit Toggles:** Custom tactile animated completion ring/check button with clear **Due Now / Overdue / Taken / Skipped** color semantics and haptic tick.

## 3. Data Presentation & Typographic Hierarchy
Data must read at a 0.5-second glance without wall-of-text crowding:
- **Single Focal Figure Rule:** Each metric tile highlights **one large tabular number** (`tnum`) + compact unit (`12sp` muted) + **1 concise status badge** (e.g., `In range`, `Fertile`, `Day 12`) + **micro-visual** (sparkline, range gauge, or segmented ring). Never stack 4 unaligned metadata strings inside one row.
- **Generous Whitespace:** Minimum `20dp` internal card padding for hero/summary surfaces, `16dp` for secondary cards, `14dp–16dp` vertical rhythm between modules, `10dp–12dp` grid gaps.
- **Medical Panel Markers (e.g., Thyroid TSH / FT4 / FT3 / Anti-TPO):** Present marker name + large reading + inline **clinical reference zone track** (with safe zone highlight + min/max labels) rather than plain hyphenated text like `Ref 0.4-4.0`.

## 4. Workflow Before Editing Production Kotlin
1. Audit current Jetpack Compose UI specs (`Theme.kt`, `Common.kt`, `HomeScreen.kt`, `HealthScreen.kt`, `CycleScreen.kt`, `MedsScreen.kt`, `OnboardingScreen.kt`).
2. Prototype visual assets, button sheets, and screen layouts with Nano Banana (`image-generator`) or connected design MCPs (`figma` / `stitch`) when available.
3. Get user approval on visual direction before modifying Kotlin/Swift UI files.
