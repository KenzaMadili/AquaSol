# AquaSol frontend redesign — "Oasis"

Pure visual redesign of `frontend/`. No change to services, utils, routes, API calls,
data shapes, role checks or business rules. Every page keeps its texts, labels and roles.

## Commits (branch `feature/frontend-redesign`)

1. Foundations — design tokens, fonts, global CSS, `src/components/ui/` primitives.
2. Shell — dark sidebar (collapsible, icon-only on tablet, drawer on phone), slim top bar
   with breadcrumb, quick jump to pages (`/` shortcut, role-filtered, no server call),
   alerts bell, profile link.
3. Dashboard — aurora hero with glass KPIs, CSS 3D model of the farm drawn only from loaded
   data, bento grid of the six sections.
4. Remaining pages — Water, Soil, Irrigation, Alerts, Solar, Weather, Farms, Farm details,
   Administration, Profile, Login.
5. Polish — loading skeletons, designed empty/error states, accessibility and contrast fixes,
   responsive pass (360 / 768 / 1280 px), dead CSS removed, dark theme.

## Design system

- Tokens in `src/index.css` (`:root`): colours, radius, shadows, spacing, type scale, motion.
  Dark theme = same token names under `:root[data-theme="dark"]`.
- Fonts (self-hosted, no CDN): Inter Variable for UI, Newsreader Variable for titles and big
  numbers (tabular digits).
- Palette: warm sand background, white cards, cedar sidebar, palm green primary, lime accent,
  lagoon for water, saffron for sun, terracotta for danger.
- Motion: CSS only. Entrance rise/fade, count-up numbers, gauge and bar fills, chart animations.
  Everything is disabled with `prefers-reduced-motion: reduce` (global rule + `useMotionOK`).

## New components

- `components/ui/`: `Card`, `Badge` + `LiveDot`, `StatPill`, `ProgressBar`, `Gauge`,
  `ToggleIndicator`, `PageHeader`, `EmptyState`, `Skeleton` / `SkeletonBlock` / `SkeletonCards`,
  `Button`, `GlassTank`, `AnimatedNumber`, `useCountUp`, `useMotionOK`, `chartTheme`, `theme`
  (light/dark), shared form, table, dialog and button styles in `ui.css`.
- `components/`: `BrandMark`, `QuickJump`, `navigation.js` (same pages and role rules as before),
  `ThemeToggle`, `MiniFarm` (farm cards, farm details hero), `LoginScene` (decorative only,
  `aria-hidden`), `dashboard/FarmScene`, `dashboard/PowerFlow`.

## Tests

- All existing tests pass unchanged.
- Added: characterization tests for `AppLayout` and `Login` (written before their rewrite),
  UI primitives, `FarmScene`, `ThemeToggle`.
- Checks run for every phase: `npm run lint`, `npm test`, `npm run build`.

## Dependencies added (allowed by the brief)

`lucide-react`, `@fontsource-variable/inter`, `@fontsource-variable/newsreader`.

## Files outside pages/components that changed

- `src/main.jsx`: imports the fonts and `ui.css`, calls `initTheme()` before the first render.
- `public/favicon.svg`: new brand mark.
- `src/App.jsx` is untouched (its lazy-loading fallback is styled from CSS only).

## Please check manually

- With the real backend (development used a local mock that mirrors the API shapes).
- Safari and Firefox (checked in Chrome only), and on a real phone.
- Dark theme: follows the system setting until the user picks one with the sun/moon button.
- Keyboard: `/` opens the quick jump; the phone drawer closes with Escape.
- Screen reader: the login error is now announced (`role="alert"`).
