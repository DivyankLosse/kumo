# Design System: Kumo (Android, Material 3 Expressive)

## 1. Visual Theme & Atmosphere
A bold, sunrise-lit Android planner. It feels like early morning before a big day: a deep ink-navy night canvas with one confident sunrise-yellow accent.
- **Density:** "Daily App Balanced" (5/10).
- **Variance:** "Offset Asymmetric" (6/10). Big left-aligned focal numbers, never centered heroes.
- **Motion:** "Fluid" (6/10).
- **Expressive shapes:** Material 3 Expressive (rounded morphing shapes, puffy cloud and soft-burst forms) are used once per screen as the visual signature.
- **Focal point:** every screen has exactly ONE emphasized element, either a number or the next action. Everything else steps down in size and contrast.
- **Brand:** "Kumo" means cloud. The brand mark is a faceless puffy cloud shape, never a mascot or character.
- **Frame:** Android phone, 412×915 dp, dark theme primary, with gesture navigation bar and status bar visible.

## 2. Color Palette & Roles
- **Night Ink** (#0E1222): app background, the canvas. Never pure black.
- **Ink Raised 1** (#151A2D): low surfaces, list background bands.
- **Ink Raised 2** (#1C2238): containers, bottom sheets.
- **Ink Raised 3** (#252C46): selected rows, chips at rest.
- **Moonlight Text** (#EEF0F8): primary text.
- **Mist Text** (#B7C0D8): secondary text, metadata, time labels.
- **Hairline** (#2E3655): dividers and timeline rail, 2 dp.
- **Sunrise** (#FFC93C): THE single accent. Primary buttons, hero surface, focal highlights, active nav pill.
- **Sunrise Ink** (#2A1F00): text and icons placed on Sunrise.
- **Data hues** (only for small marks such as timeline capsules, category icons and chart series, never for large surfaces or buttons):
  - Career Sky #8FB4FF
  - Fitness Coral #FF9A7A
  - Health Mint #5AD3B4
  - Communication Lilac #C2A8FF
  - Fixed blocks Slate #8C95AE
  - Money In #5AD39A
  - Money Out #FF8A80
- **Light theme:** Sunrise Paper (#FBF7EF) canvas, Deep Sunrise (#8A6100) accent, Ink text (#1D1B16).
- **Banned:** purple or blue neon, gradients on text or buttons, glowing outer shadows, rainbow category colors on big surfaces.

## 3. Typography Rules
- **Display:** Bricolage Grotesque, Bold/ExtraBold, tight tracking (-1.5%). Used only for the focal number and screen titles. Sizes 56 / 34 / 22 sp.
- **Body:** Figtree, Regular/Medium/SemiBold. 16 sp body, 13 sp labels, line height 1.5.
- **Numbers:** tabular figures for money, timers and times.
- **Max 4 type sizes per screen.**
- **Money format:** Indian rupee with Indian grouping: ₹1,24,350 and ₹8,437.50.
- **Banned:** Inter, Roboto as the display face, any serif, all-caps paragraphs, emoji.

## 4. Component Stylings
- **Primary button:** full pill, Sunrise fill, Sunrise Ink label, 56 dp tall. One per screen.
- **Secondary button:** full pill, 1.5 dp outline or tonal Ink Raised 3 fill.
- **Hero surface:** 32 dp corner radius, solid Sunrise fill with Sunrise Ink text. Used once, on Home.
- **Objects:** 20 dp radius containers, only for things you can tap. No cards inside cards; lists use spacing and hairlines instead of a box per row.
- **Timeline capsule:** a vertical 44 dp-wide pill whose height scales with duration. A tinted data hue at 22% fills it, with the category icon at the top. A done block is fully filled with a check. The live block fills from the top with progress.
- **Chips:** 12 dp radius, Ink Raised 3 at rest, Sunrise outline when selected.
- **Bottom navigation:** 5 items (Home, Planner, Money, Career, You). The active item gets a Sunrise pill indicator behind the icon.
- **Inputs:** label above, large amount input in Bricolage 56 sp for money entry.
- **Loading:** skeleton rows shaped like the real list; the Material morphing loading indicator for waits.
- **Empty states:** the cloud shape plus one plain sentence and one action.

## 5. Layout Principles
- 20 dp side margins, 8 dp spacing grid, generous vertical gaps (28 dp) between sections, and more space above a section title than below.
- Left-aligned headers with the focal number top-left; actions bottom-anchored in thumb reach.
- No horizontal scroll except intentional chip rows and the day strip.
- 48 dp minimum touch targets.

## 6. Motion & Interaction
- Material 3 Expressive spring physics: buttons press to 96% scale and spring back.
- Checkmarks morph from circle to check badge. Money and timer numbers roll to new values.
- Lists animate insert and remove; deleting shows an Undo snackbar.
- One expressive shape moment per screen (a cloud morph or a soft burst). No infinite floating or bobbing decoration.

## 7. Anti-Patterns (Banned)
- No mascots, cartoon animals or character illustrations.
- No emoji. No sparkle or magic-wand "AI" icons.
- No pure black. No neon or glow. No gradient text.
- No identical card grids. No card for every row.
- No em dashes or middle-dot separators in copy; use commas and line breaks.
- No AI copy words: seamless, elevate, unlock, supercharge, effortless.
- No fake round stats. Use realistic numbers such as ₹8,437 or 3 h 25 min.
- No generic names (John Doe, Acme). Use Indian names such as Aarav, Meera, Rohan.
- No centered hero text.
