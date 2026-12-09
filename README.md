# SmartExpenseTracker

![CI](https://github.com/alveru/SmartExpenseTracker/actions/workflows/android-ci.yml/badge.svg)

A Kotlin Multiplatform (Android + iOS) expense tracker you talk to. Type things like
*"I spent 35 on gas and 14 on food yesterday"* or *"how much did I spend on food last month?"*
and a Gemini-powered agent logs the expenses or answers from your own data.

<!-- Add a screenshot or short screen recording here. It is the single biggest README upgrade. -->

## How it works

The model is only a **translator** from natural language to structured commands. Your code and
your database stay the source of truth.

```
ExpenseScreen (Compose Multiplatform)
      │
ExpenseViewModel ──────────────► ExpenseAgentService ──► Gemini (REST, function calling)
      │                                   │
      └──────► ExpenseRepository ◄────────┘
                    │
              SQLDelight (SQLite)   ← expect/actual driver per platform
```

- **Tool calling, two tools:** `addExpense` and `getExpenseSummary`. The model never does arithmetic;
  totals are computed in code and returned to it.
- **Dates:** the model resolves relative phrases ("yesterday", "last Sunday") into `YYYY-MM-DD`
  strings, given today's date and time zone in the system instruction. Code converts them to UTC
  epoch millis for storage. Range queries are half-open (`start <= date < end`).
- **Human in the loop:** the agent has no delete tool. Deleting is a UI action behind a
  confirmation dialog.
- **Stateless prompts:** each prompt is independent; history lives in the database, not in a chat.
- **Every tool call gets a response** (matched by `id`), as Gemini 3 requires.

## Tech stack

Kotlin 2.5 · Compose Multiplatform · SQLDelight · Ktor client · Koin · kotlinx-datetime ·
kotlinx-serialization · Gemini API (function calling)

## Project structure

```
androidApp/   Android entry point (Application, MainActivity)
iosApp/       iOS entry point (SwiftUI host for the shared Compose UI)
shared/
  commonMain/ UI, ViewModel, domain, repository, Gemini agent, date utilities
  androidMain / iosMain   platform pieces (SQLite driver, logger, clock)
```

## Getting started

1. Get a Gemini API key at <https://aistudio.google.com/apikey>.
2. Copy `local.properties.example` to `local.properties` and set `GEMINI_API_KEY`.
   (`local.properties` is git-ignored. Android Studio adds `sdk.dir` itself.)
3. Run:
  - **Android:** `./gradlew :androidApp:assembleDebug`, or use the run configuration in Android Studio.
  - **iOS:** open `iosApp/` in Xcode and run it. Set your own `TEAM_ID` in
    `iosApp/Configuration/Config.xcconfig` to run on a device.

Gradle provisions the required JDK automatically.

## Tests

```
./gradlew :shared:testAndroidHostTest
./gradlew :shared:iosSimulatorArm64Test
```

Currently covers the date utilities (parsing and day-boundary logic). Agent parsing and totals
tests are planned.

## Known limitations

- **The API key is compiled into the app.** That is fine for local development, but anyone can
  extract it from a shipped build. The planned fix is a small backend proxy (Ktor) that holds the
  key server-side. Until then, use a restricted, low-quota key and never publish a build.
- Totals are summed per category without currency conversion.
- Amounts are stored as `Double`; integer minor units would be more robust for money.
- Prompts and expense data are sent to Google's Gemini API.

## Roadmap

- [ ] Ktor proxy so the API key never ships in the app
- [ ] Date-range filter in the UI
- [ ] Delete/edit via the agent, routed through the confirmation dialog
- [ ] Agent tests with a mocked HTTP engine, plus a small eval set of prompts
- [ ] CI (build + tests)
