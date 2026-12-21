# Frontend (React, shadcn/ui)

## Structure (feature-based) React + shadcn/ui

```
frontend/src/
├── app/                     # router, providers, layouts
├── components/
│   ├── ui/                  # shadcn primitives (generated, do not hand-edit)
│   └── shared/              # app-wide reusable components
├── features/
│   └── <feature>/
│       ├── api/             # API calls + query/mutation hooks
│       ├── components/      # feature-only components
│       ├── hooks/
│       ├── schemas.ts       # zod schemas + inferred types
│       ├── types.ts
│       └── index.ts         # public API of the feature
├── pages/                   # thin route components, composition only
├── hooks/                   # generic hooks
├── lib/                     # utils.ts (cn), api client, constants
└── main.tsx
```

## Preferences
- Keep pages thin: read route params, pick a layout and compose feature components. Business logic lives in `features/`.
- No cross-feature imports; combine features in `pages/`. Import features only via their `index.ts`.
- Dependency flow: `app -> pages -> features -> components/hooks/lib`. Never upward.
- Add shadcn components via the shadcn CLI (with pnpm). To customize, wrap in `components/shared/`; do not edit `components/ui/`.
- Use `cn()` from `@/lib/utils` and the `@/` alias. No `../../..` imports.
- Naming: all source filenames use kebab-case, including components (`login-form.tsx`) and hooks (`use-xxx.ts`).
- Page naming: `<entity>-<view>-page.tsx` (e.g. `product-list-page.tsx`, `product-detail-page.tsx`). Group by domain when `pages/` grows (`pages/product/`).
- URL paths use kebab-case (`/forgot-password`).

## Lessons
- When stacking rows with leading icons, share a fixed icon size, left edge and label gap instead of padding individual rows differently.
- When mixing native and custom form controls, check computed typography and test clicking the whole picker field on desktop.
- When placing related forms side by side, align matching field rows and check their rendered heights including headings and dividers.
- When testing phone login, verify the actual LAN origin against the API instead of relying on localhost with a mobile viewport.
- When a mobile form needs persistent actions, scroll only its content and verify both bars stay in place at both scroll limits.
- When laying out action tiles, align icons and first text lines from a shared top inset instead of centering each group independently, and verify wrapped labels on mobile and desktop.
- When styling shadcn interfaces, use only existing theme colors instead of introducing custom colors or deriving new hues.
- When creating or renaming React files, use kebab-case filenames instead of matching symbol casing. Keep component names in PascalCase and hook names in camelCase.
- When an API is unavailable, isolate mock data and interactions in the feature instead of inventing a backend contract or completing every dependent flow.
- When running frontend tests, track the processes you start, stop them in a finally block even on failure or cancellation, and verify they exited and released their ports instead of leaving them running. Preserve pre-existing processes.
- When naming a page and its feature, use their purpose (IntroductionPage, introduction) instead of assuming the root route should be named HomePage.
- When styling a header logo, align the visible artwork with adjacent text, account for uneven image padding, and verify contrast in both themes instead of placing it on a fixed white tile.
- When integrating a frontend with a configured API URL, preserve direct requests instead of silently adding a development proxy to bypass CORS.
- When submitting a centered form, keep its dimensions and field styling stable instead of shifting the layout or dimming every input.
- When sizing header menus, balance comfortable tap targets with the surrounding header proportions instead of enlarging every element to 48px.
- When adapting a visual reference, preserve its section order, hierarchy and spacing instead of redesigning areas the user did not ask to change.
- When adapting mobile screens for desktop, align shared navigation and size content for the available width instead of retaining a phone-width layout.
- When sizing related forms, share layout and control dimensions and verify their rendered bounds at the same viewport instead of choosing separate sizes per screen.
- When centering a login form, group the title, fields and submit button together and anchor the registration prompt at the bottom instead of distributing all elements evenly.
- When adding visible text to a localized page, use translation keys for all supported languages instead of hardcoding one language.
- When grouping related card details, use concise labels and shared alignment for expandable and static rows instead of styling each section independently.
- When displaying timestamps, put the 24-hour time before the date instead of relying on the default locale order.
- When aligning related buttons, match their height, typography and icon sizing to peer controls instead of enlarging individual buttons.
- When multiple requests populate a form section, use one contextual retry action for failed requests instead of separate buttons per request.
- When IDs distinguish duplicate names in a dropdown, show IDs in the options instead of repeating them below the selected name.
- When an uneven grid leaves excessive empty space on mobile, use full-width rows with aligned labels and counts instead of oversized tiles.
