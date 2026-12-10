<p align="center">
  <img src="docs/assets/banner.svg" alt="Kumo: Build the person you want to become." width="100%">
</p>

<p align="center">
  <a href="https://github.com/DivyankLosse/kumo/actions/workflows/android.yml"><img alt="Android build" src="https://github.com/DivyankLosse/kumo/actions/workflows/android.yml/badge.svg"></a>
  <a href="https://github.com/DivyankLosse/kumo/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/DivyankLosse/kumo?color=FFC93C&labelColor=0E1222"></a>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4-8FB4FF?logo=kotlin&logoColor=white&labelColor=0E1222">
  <img alt="Material 3 Expressive" src="https://img.shields.io/badge/Material%203-Expressive-FFC93C?logo=materialdesign&logoColor=white&labelColor=0E1222">
  <img alt="On-device AI" src="https://img.shields.io/badge/AI-on--device-5AD3B4?labelColor=0E1222">
  <img alt="Offline first" src="https://img.shields.io/badge/offline-first-5AD39A?labelColor=0E1222">
  <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/license-MIT-FBF7EF?labelColor=0E1222"></a>
</p>

<p align="center">
  <b>Plan the day, track your money, focus on what matters, and recover when the day goes sideways.</b><br>
  A native Android planner, budget tracker and focus timer in one app. No account, no cloud, no invented numbers.
</p>

<p align="center">
  <img src="docs/assets/screens/home.png" width="31%" alt="Home: the next block, quick add and this month's money">
  <img src="docs/assets/screens/planner.png" width="31%" alt="Planner timeline with duration capsules and recovery">
  <img src="docs/assets/screens/money.png" width="31%" alt="Money: what's left, spend vs pace, budgets">
</p>
<p align="center">
  <img src="docs/assets/screens/money2.png" width="31%" alt="Recent transactions, subscriptions and goals">
  <img src="docs/assets/screens/focus.png" width="31%" alt="Focus: wavy progress ring with the cloud mark">
  <img src="docs/assets/screens/money_light.png" width="31%" alt="Light theme">
</p>

## What it does

| | |
|---|---|
| 🗓️ **A planner that adapts** | Day timeline where each block's height is its length. Free gaps show as "45 min free". Missed blocks offer Recover, Shorten, Defer or Drop, with undo. A minimum viable day keeps only your essentials. Sleep hours are protected. |
| 💸 **Budget tracker (INR)** | One number up top: what's left this month. A spend-vs-pace chart, category limits, recurring bills and subscriptions, savings goals, and splits with friends (who owes whom, settle up). |
| 🧠 **On-device AI** | Scan a receipt and ML Kit reads the total, date and shop on your phone. Bank SMS import parses transaction messages locally and queues them for you to confirm. Quick add understands "chai 20", "250ml water", "45m gym". Spending insights such as "Food is on pace to overshoot by ₹1,026". |
| ⏱️ **Focus sessions** | A wavy progress ring with the cloud mark growing as you focus. It survives the app being closed, and logs time against the block you're working on. |
| 🎯 **Career, fitness and more** | A 4-phase AI/ML roadmap with proof of work, a workout logger with PRs and overload trends, nutrition (manual only, never estimated), academics, communication, posture and grooming. |
| 🔔 **Quiet by default** | Three reminders on by default, plus quiet hours. Done and Snooze straight from the notification, and a home-screen widget with +water and "next block done". |
| 🔒 **Yours, offline** | Everything stays on the phone (Room + DataStore). One-tap JSON backup and restore, and CSV export, money included. |

## Install

Download the APK from the [latest release](https://github.com/DivyankLosse/kumo/releases/latest) and open it on Android 8.0 or newer. Allow "install unknown apps" for your browser or file manager when asked. It updates in place over earlier Kumo releases signed with the same key.

**Bank SMS import is off until you turn it on** (Money, then To review). Android then asks for SMS permission. Messages are read and parsed on the phone only, and nothing is uploaded.

## Build

Requires JDK 17 and the Android SDK with platform 37.1:
```bash
brew install openjdk@17 android-commandlinetools
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
./gradlew :app:assembleDebug                 # APK
./gradlew :app:testDebugUnitTest             # JVM tests
./gradlew :app:connectedDebugAndroidTest     # needs a running emulator or device
```
**Stack:**
- Build: AGP 9.5 (built-in Kotlin), Kotlin 2.4, compileSdk 37.1, targetSdk 35
- UI: Compose BOM 2026.12 (Material 3 1.5 Expressive)
- Data and background: Room 2.8, DataStore, WorkManager, Glance
- On-device text recognition: ML Kit 16

Release builds are signed in CI from repository secrets. Pushing a `v*` tag attaches the signed APK and AAB to a GitHub Release.

## Architecture
- `domain/`: pure Kotlin.
  - Planning: scheduling rules, the overload analyzer and recovery planner, metrics.
  - Money: INR formatting, budget insights.
  - `parse/`: bank SMS, quick-add and receipt parsers, plus the category guesser.
- `data/local/`: Room DB v3 (normalized entities, migrations 1→2→3 with tests).
- `data/`: `repository/` (domain rules on top of DAOs), `sms/` (inbox importer), `backup/` (JSON + CSV), `coach/` (structured, grounded AI coach client).
- `ui/`:
  - `theme/`: Bold Sunrise tokens, bundled Bricolage Grotesque and Figtree, expressive motion
  - `brand/`: the cloud mark (Material shape morph)
  - `components/`, `screens/`, `navigation/`
- `work/` (reminders) and `widget/` (Glance).
- Design: [DESIGN.md](DESIGN.md), references in [.design/](.design), roadmap in [docs/ROADMAP-v1.0.1.md](docs/ROADMAP-v1.0.1.md).

## Data and privacy
- **Money:** stored as whole paise (`Long`), never floating point. Imported transactions stay "pending" until you confirm them.
- **Backup:** covers every table. A unit test fails if a new table is missing from it. Photos and voice notes stay on the device and are not in backups.
- **AI:** receipt OCR, SMS parsing, quick add and insights all run on the phone. The optional AI Coach talks only to a proxy you run, and it drops any AI line whose numbers aren't in your own data.

## Tests
- **JVM (104):** scheduling and recovery (including 300 random layouts), overload analysis, money maths and insights, the SMS/quick-add/receipt parsers (70+ samples), backup coverage, the focus timer, quick actions, and the coach contract.
- **Instrumented (40, API 35 emulator):** migrations 1→2→3, repositories, backup restore, reminder notifications, navigation through every tab and module, the focus session, and quick add logging an expense.

## Known limitations
- The bank SMS parser covers common English formats from major Indian banks and UPI apps. Unknown senders and unusual formats are skipped, not guessed.
- Receipt reading works best on printed English receipts with a labelled total. You always confirm before saving.
- Tested on emulators; real-device testing is ongoing.
- The internal Kotlin package is still `com.ascend.app`; the app ID is `app.kumo.planner`.

## License

[MIT](LICENSE) © 2026 Divyank Khewale. Fonts: Bricolage Grotesque and Figtree under the SIL Open Font License (see `app/src/main/assets/licenses`).
