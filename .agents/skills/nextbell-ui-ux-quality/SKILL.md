---
name: nextbell-ui-ux-quality
description: Designs, reviews, and improves NextBell's Android native UI and React/Electron desktop interface with consistent visual quality, accessibility, responsiveness, motion, and performance. Use for UI, UX, theme, animation, layout, typography, and interaction tasks.
---

# NextBell UI/UX Quality

## Identify the target client first

- Android student UI: native Android Views built in `MainActivity.java` and Android resources.
- Desktop UI: React 19 in `src/`, hosted inside the Electron shell in `desktop/`.
- Root Vite browser build: an older prototype, not the Android app.
- Do not apply React-specific instructions to Android Java Views, or claim an Electron-only feature exists on Android.

## Design goals

NextBell should feel like a crafted, fast, trustworthy student productivity product—not a generic AI-generated dashboard.

- Establish a coherent design system: semantic surface/background/text/accent roles, spacing scale, typography hierarchy, corner radii, elevation, icon sizing, and component states.
- Use restrained glass-like materials only where they improve hierarchy. Maintain readable contrast and avoid excessive blur, glow, gradients, or nested cards.
- Prioritize clear information hierarchy for the next class, timetable, attendance, planner deadlines, and money summaries.
- Prefer stable visual rhythm, consistent component alignment, purposeful whitespace, legible numeric values, and concise microcopy.
- Motion should communicate state or navigation. Keep transitions short and interruptible; respect reduced-motion/accessibility settings where supported.
- Make loading, empty, error, disabled, permission-denied, and success states intentional rather than leaving blank screens.
- Ensure touch targets, focus states, text scaling, contrast, and small-screen layouts are usable.
- Keep scroll performance smooth; avoid unnecessary nested layouts, expensive shadows/blur, repeated layout passes, and heavy animations.

## Implementation rules

1. Audit the current screen, theme constants, existing component helpers, and navigation before editing.
2. Reuse and extend existing tokens/styles rather than introducing a parallel visual system.
3. Preserve all existing behaviours, state transitions, accessibility labels, and persistence semantics during visual changes.
4. Do not add a dependency for a small visual effect.
5. On Android, use native components and compatible APIs; do not add Compose as an incidental UI rewrite.
6. On desktop, maintain Electron's security model: renderer code must not gain unrestricted Node access; use the existing preload bridge for explicitly exposed functionality.
7. Test light/dark themes and all supported theme modes; do not assume a color change alone makes a distinct theme.
8. Use UI UX Pro Max design intelligence when that skill is installed. Use Vercel React/web design guidance only for the React/Electron client, not native Android.

## Visual verification

Run the relevant app and inspect the actual screen at a phone-sized viewport and, for desktop, narrow and wide windows. Check alignment, clipping, scrolling, contrast, keyboard interaction, and state transitions. If visual tools are unavailable, say so and provide the exact checks that remain; do not claim visual verification.
