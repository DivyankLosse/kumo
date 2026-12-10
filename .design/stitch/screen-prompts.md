# Stitch screen prompts for Kumo

Paste `DESIGN.md` (this folder) into Stitch first as the design system, or prefix each prompt with "Follow the Kumo design system." Generate one screen per prompt, Android, dark theme.

## 1. Home
Android Home screen for "Kumo", a personal planner. Status bar at top.
- Left-aligned greeting "Good morning, Aarav" in Bricolage 34 sp, with "Wednesday, 9 December" above it in Mist Text.
- Hero: a bold Sunrise-yellow surface with 32 dp corners, labelled "Now".
  - Focal title "Career learning" in 34 sp Sunrise Ink, with "15:15 to 17:15, Career" under it.
  - A small faceless puffy cloud shape top-right in Sunrise Ink.
  - Two pill buttons: "Start focus" (ink filled) and "Mark done" (ink outline).
- Below the hero, a compact "Today" row without a card:
  - three small progress arcs: blocks 6/15, career 1.5/4 h, protein 64 g
  - one plain status line "Today has 45 min of slack"
- A "Money this month" strip: "₹8,437 left of ₹22,000" with a thin spend-pace line, and "2 to review" in Sunrise.
- Bottom navigation: Home (active, Sunrise pill), Planner, Money, Career, You.

## 2. Planner (timeline)
Android Planner screen, vertical day timeline.
- Title "Planner" left. A Day/Week segmented control on the right. A horizontal 7-day strip with Thursday 10 selected in a Sunrise pill.
- A slim warning banner: "Today is 92% booked, 18 min of slack" with a "Review" text action.
- Timeline rows. Each row has:
  - the start time on the left
  - a vertical pill capsule on a hairline rail, with height proportional to duration, a tinted data hue and the category icon at its top
  - title and "08:00 to 14:00" to the right
  - a circular check on the far right
- Rows:
  - 06:30 Wake up and hydrate (done, filled mint)
  - 06:40 Posture and mobility (missed, with a tonal "Recover" pill)
  - 07:30 Commute (slate)
  - 08:00 College (tall slate capsule, live, half filled with progress, "now")
  - a dashed rail segment with "45 min free" in Sunrise and an "Add block" text button
  - 15:15 Career learning (tall sky capsule)
- A Sunrise FAB "Add block". No cards around rows.

## 3. Focus session (running)
Android focus timer screen, minimal.
- Task title "Career learning" centered near the top in 22 sp.
- A large circular WAVY progress ring (Material 3 Expressive) in Career Sky, about 300 dp, 40% complete.
- Inside the ring, a faceless puffy cloud shape halfway through morphing from a round cookie shape into a full cloud, in Career Sky.
- Under it, the timer "27:14" in Bricolage 56 sp with tabular figures, and "of 45 min" in Mist Text.
- Bottom: two large pill buttons side by side, "Pause" (tonal) and "End" (outline).
- No other decoration.

## 4. Money (budget overview)
Android Money screen.
- Title "Money" left with a month switcher "December 2026" and chevrons.
- Focal number top-left: "₹8,437 left" in Bricolage 56 sp, with "of ₹22,000 budgeted, day 9 of 31" under it.
- A spend chart: a cumulative spend line in Money Out coral against a dashed even-pace line, with a small "₹1,180 over pace" marker where it crosses.
- A Sunrise-outlined row: "3 transactions to review, from bank SMS", with a chevron.
- A three-button group: "Add expense" (Sunrise filled), "Add income", "Scan receipt".
- "Budgets" list without cards, each row a category icon, name, a thin progress bar and "₹3,240 of ₹5,000":
  - Food (one row flagged "on pace to overshoot by ₹1,180")
  - Transport, Subscriptions, Groceries
- "Recent" list grouped by day: Swiggy ₹286, Metro card ₹500, Salary +₹38,500 in Money In green.

## 5. Review queue
Android screen "To review", imported from bank SMS. Each item:
- the merchant or UPI handle ("swiggy@axl") and amount ("−₹286.00")
- date and account tail ("Today 13:42, HDFC ••4821")
- a suggested category chip ("Food") that can be changed
- three actions: "Confirm" (Sunrise pill), "Edit", "Ignore"
Show 3 items. An info line at top: "Read on your phone only. Nothing is uploaded." Empty state variant: the cloud shape with "All caught up."

## 6. Add expense (bottom sheet)
Android modal bottom sheet over the Money screen, 28 dp top corners, Ink Raised 2.
- A Expense/Income segmented toggle.
- A huge amount field "₹ 286" in Bricolage 56 sp, with a numeric keypad below.
- A category chip row (Food selected with Sunrise outline, Transport, Groceries, Bills, Shopping).
- Fields "Merchant or note" and "Date: Today".
- A quick-add hint line in Mist Text: "Tip: type 'chai 20' anywhere to log fast."
- A full-width Sunrise pill "Log expense".
