---
name: nothing-os-compose
description: >-
  Apply authentic Nothing OS–inspired monochromatic AMOLED design tokens, open-source
  dot-matrix typography (Doto + Space Grotesk/Geist + Space Mono), mechanical zero-overshoot
  motion, sliding pill navigation, and Canvas dot-matrix glyphs in Jetpack Compose apps.
  Use when designing, building, or refactoring Monk App UI screens, sheets, widgets, or overlays.
---

# Nothing OS Compose Design System

## Core Palette (AMOLED Strict)
- Canvas: `#000000` (true AMOLED black — never grey `#0D0D0D` or warm obsidian `#0A0907`).
- Surfaces: `#141414` (sheets/cards), `#1C1C1C` (elevated cards/dock/inactive circles), `#292929` (pressed/selected grey).
- Hairline border: `1.dp` `Color.White.copy(alpha = 0.10f)` (strong `0.16f`). Zero drop shadows on black.
- Ink: `#FFFFFF` (primary), `#B1B3B3` / `White@0.50f` (dim metadata/kickers).
- Signal Red: `#D71921` (pressed `#B21319` — always darken ~12% on press, never lighten).
  - **Budget: 0–2 elements per screen.** Live pulse dot, limit-exceeded alert, destructive confirm, active timer stop only.
  - Never use red for normal primary buttons, selected tabs, body text, or whole card fills.
- Solid Yellow (Rare): `#FFC700` (pressed `#E5B300`).
  - Occasional high-intent highlight only (Essential/AI action orb, streak freeze/milestone dot). Never mix with red in the same card.

## Inversion Rule (How "Active" Looks)
- Active states **invert**, they do not colorize:
  - Primary CTA: solid `#FFFFFF` fill + `#000000` text.
  - Switch ON: `#FFFFFF` track + `#000000` thumb (OFF: bordered dark track + hollow white ring thumb).
  - Selected nav tab: raised sliding pill knob in inverted contrast.
  - Selected radio: `20.dp` hollow circle morphing to thick `#FFFFFF` donut ring (`0.8→1.0`, `140ms`).
  - Selected segment: **physically sliding** inverted thumb pill (`280ms`), never an instant fill repaint.

## Typography (SIL OFL 1.1 Only — Never Ship Proprietary Nothing Fonts)
- Never bundle `NDot 55`, `NType 82`, or `Lettera Mono LL`.
- Hero numerals & display wordmarks ONLY: **Doto** at weight `400–500` (heavy `700/900` smears dots together).
- Headings & body: **Space Grotesk** (or **Geist**).
- Uppercase kickers (`+0.16em` tracking), timestamps, bracketed counters `[ 42 ]`, fine print: **Space Mono** (`tnum`).

## Motion & Haptics
- Zero bouncy springs! Use mechanical zero-overshoot easing:
  - Move/slide: `CubicBezierEasing(0.4f, 0f, 0.2f, 1f)` (`280ms`)
  - Expand/enter: `CubicBezierEasing(0.2f, 0f, 0f, 1f)` (`200–280ms`)
  - Press: scale `0.97f` + opacity `0.85f` (`140ms`)
- Tab switch: **in-place `200ms` crossfade** (no horizontal slide); header & bottom pill dock stay pinned.
- Nav knob: slides + stretches `~1.35–1.45×` wide mid-travel (`280ms`).
- LED pulses: mechanical stepped opacity (`steps(4)` over `1s`), never blurry breathing halos.
- Haptics only (no UI tap sounds): `performCrispHaptic(context, strong)`; tick on discrete value changes only.

## Dot-Matrix & Icons (Guardrails)
- Status icons: `9×9` Compose `Canvas` dot grids of **complete circles** (never `clip`/`mask` that chops dots into half-circles).
- Hero glyphs: `25×25` circular dot-matrix `Canvas` with discrete dot-flip morph (`~140ms` staggered).
- Never use unicode symbols (`✕`, `▶`, `⏮`) as icons — use vector icons (`1.5–2.dp` stroke) or Canvas dot grids.
