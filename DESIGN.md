# Kumo — Design system "Bold Sunrise" (v1.1, Material 3 Expressive)

Direction C, chosen 2026-12-09. References: `.design/inspiration.md` (Copilot Money, Structured, M3 Expressive).

**Promise:** make meaningful progress without needing a perfect day.
**Personality:** practical and confident. Bold shapes and colour carry hierarchy; The cloud mark appears only at moments that earn it.

## 1. Principles
1. **One focal point per screen:** a single emphasized number or action ("Next: Career learning, 15:15", "₹8,420 left"). Everything else steps down.
2. **Shape and colour over boxes:** big tonal surfaces and a few strong shapes, not a stack of identical cards. Cards only for tappable objects.
3. **One expressive moment per screen:** one morphing shape or one celebratory spring, never several.
4. **Honest data:** no invented numbers; imported or estimated values are labelled.
5. **Fast to log:** common actions take 1–2 taps.

## 2. Colour (Material roles, `ui/theme/Theme.kt`)
| Role | Dark (default) | Light |
|---|---|---|
| background | `#0E1222` ink | `#FBF7EF` sunrise paper (chosen to match the warm primary) |
| surfaceContainerLow → Highest | `#151A2D` `#1C2238` `#252C46` `#2F3755` | `#F4EEE2` `#EEE6D6` `#E7DDCA` `#DFD3BD` |
| primary (Sunrise) | `#FFC93C` on `#2A1F00` | `#8A6100` on `#FFFFFF` |
| secondary (Sky) | `#8FB4FF` on `#0A2556` | `#2F5BB8` on `#FFFFFF` |
| tertiary (Coral) | `#FF9A7A` on `#4A1405` | `#B4452A` on `#FFFFFF` |
| money positive / negative | `#5AD39A` / `#FF8A80` | `#1F7A4C` / `#B3261E` |

**Category accents** (small marks only: icons, timeline capsules, chart series):
- Career `#8FB4FF`
- Academics `#FFC93C`
- Fitness `#FF9A7A`
- Health `#5AD3B4`
- Money `#5AD39A`
- Communication `#C2A8FF`
- Social `#FF9CCB`
- Fixed (college/commute) `#8C95AE`

Light mode uses the deeper tone of each. Never more than 3 accents visible in one viewport region. No gradients except Kumo's sky.

## 3. Type (bundled fonts, `res/font`)
- **Display:** Bricolage Grotesque SemiBold/Bold. Used for the focal number and screen titles only.
- **Body/labels:** Figtree Regular/Medium/SemiBold.
- **Numerals:** tabular (`tnum`) everywhere a number can change.
- **Scale (max 4 sizes per screen):**
  - Display 52/56, -1.5 tracking (the focal number)
  - Title 24/30
  - Body 16/24
  - Label 13/18
  - Material roles map onto these.

## 4. Shape
- **Radius scale:** 12 (chips, small), 20 (objects/cards), 32 (hero surfaces and sheets), full (pills/buttons).
- **Expressive shapes** (`MaterialShapes`): exactly one per screen. Uses:
  - the progress badge on Home
  - the category icon container in the timeline
  - the celebration burst

## 5. Motion (`MotionScheme.expressive()` via `MaterialExpressiveTheme`)
- Spatial springs from the theme's motion scheme for movement; effects springs for colour/alpha.
- Press: scale 0.96, spring back. Toggles and checkmarks: shape morph (circle → check badge), no bounce on high-frequency controls.
- Numbers: animate to the new value (money, rings, timers).
- Lists: animated insert/remove/reorder; delete shows "Undo" in a snackbar and re-inserts in place.
- Navigation: predictive back; push/pop slide 260/200 ms. Card → detail uses a shared-element transition for money and task details only.
- Reduce motion (system animator scale 0): instant, crossfade only; loading indicator becomes static.

## 6. Components (`ui/components`)
- `FocalNumber`: emphasized display number with label and delta
- `TimelineCapsule`: Planner block; height scales with duration, icon in expressive shape
- `GapPrompt`: dashed connector + "45 min free" + action
- `MoneyPaceChart`: cumulative spend vs even pace line, with over marker
- `CloudMark`: morphing brand shape (focus, empty states, celebration)
- `ReviewQueueRow`: imported item with Confirm/Edit/Ignore
- `QuickAddBar`: one text field that parses "chai 20", "250ml water", "45m gym"
- Buttons: M3 `ButtonGroup` for 2–3 related actions; one filled primary per screen.
- Loading: `LoadingIndicator` (morphing) for waits longer than 300 ms; skeletons shaped like the content for lists.

## 7. Navigation
Five tabs:
- **Home:** today's next action, day status, money snapshot
- **Planner:** timeline
- **Money:** budget, transactions, splits, review queue
- **Career:** roadmap and proof of work
- **You:** profile, Fitness, Academics and other modules, settings

Fitness moves into You, with a Home shortcut. Rail on width ≥ 600 dp.

## 8. Brand mark (the bear is retired)
"Kumo" means cloud. The mark is an expressive **cloud shape** (Material `MaterialShapes.Puffy`-style, no face, no character art).
- Launcher icon: the cloud on ink, sunrise yellow.
- Focus: a wavy progress ring around the cloud. The cloud morphs from a round shape to the full puffy cloud as the session completes, and finishing plays one shape burst.
- Empty states: the cloud plus one plain sentence.
- Removed in v1.1: the Rive bear, the Canvas bear, the cosmetic shop and the park. Their old tables stay unused for backup compatibility.

## 9. Copy rules
- No em dashes and no middle-dot separators: use commas, colons or line breaks.
- Buttons name the action ("Log expense", "Start focus", "Move to 19:30").
- Money is always shown as ₹ with Indian grouping (₹1,00,000).
- Nothing is called a failure; missed items are "to recover".

## 10. Verify
- Emulator phone (1080×2400) and tablet (2560×1600) screenshots.
- Dark and light themes; font scale 1.3.
- Reduce motion on.
- Count slop hits (`frontend-director/references/slop.md`): zero HARD.
