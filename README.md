# Habit Tracker

[![CI](https://github.com/tomas-feith/habit_tracker/actions/workflows/ci.yml/badge.svg)](https://github.com/tomas-feith/habit_tracker/actions/workflows/ci.yml)

A personal Android habit tracker built around the ideas in James Clear's *Atomic Habits*.
Native Kotlin + Jetpack Compose. No account, no server, and no `INTERNET` permission — the
app itself never talks to anything. Your history is backed up by Android to your own Google
account; see [Your data](#your-data) for exactly what that means and how to turn it off.

The app is built around a visible chain of cells (a "mosaic") so progress is obvious at the
moment you decide whether to act. Habit tracking works, per Clear, because it makes an
action immediately satisfying when its real payoff is months away.

## The one rule everything else follows

**A solid cell always means "a good day."** For every habit type, without exception.

Habits differ in what *produces* a good day, never in how the mosaic reads. If solid meant
"you did it" for one habit and "you failed" for another, the mosaic would stop being
glanceable, which is the only reason it exists.

## The habit model

Three independent axes. Any combination is valid.

### Polarity — what you log

| Polarity | Example | You log | An untouched period becomes |
| --- | --- | --- | --- |
| Positive | "Cook healthy food" | completions | a **miss** |
| Negative | "Don't buy McDonald's" | slips | a **success** |

That rollover asymmetry is the whole mechanic. A negative habit is clean by default and
you only ever record the slips.

### Cadence — what a cell means

| Cadence | Example | One cell is |
| --- | --- | --- |
| Daily | "Read 20 pages" | one day |
| Specific days | "Gym on Mon/Wed/Fri" | one day (off-days render as faint dashes) |
| N times per week | "Workout 3x/week" | **one week** |

For times-per-week habits no individual day can fail, only the week can fall short, so the
strip is drawn in weeks and streaks are counted in weeks. The home row shows live progress
(`2 of 3 this week`). A target of 1 ("Try a new recipe weekly") shows a plain check instead
of a one-pip row.

A weekly target reads as a **floor** for a positive habit ("at least 3x") and an
**allowance** for a negative one ("at most 2x"), which is where "Eat out at most twice a
week" comes from for free.

### Strictness — what a miss costs

| Strictness | First miss | Second consecutive miss |
| --- | --- | --- |
| Standard (default) | amber, chain intact | breaks the chain |
| Strict | breaks the chain immediately | — |

Standard implements Clear's **"never miss twice"**: one gap is noise, two is the start of a
new habit. A pure don't-break-the-chain counter is brutally fragile — a 40-day streak wiped
by one sick day is exactly when people quit — so an isolated miss stays recoverable.

Strict is for habits where the single instance *is* the harm rather than a data point in a
trend. Those lead with a days-since counter, since that number is the whole point.

### Two numbers, deliberately

- **`currentStreak`** — consecutive good periods. Resets on any miss. The honest number,
  and the headline for strict habits.
- **`chainLength`** — periods back to where the chain actually *broke*, surviving isolated
  misses. The headline for standard habits.

## Pausing

Holidays, illness and injuries are not failures, and a tracker that scores them as failures
is a tracker people abandon. Any habit can be paused, and the top bar has a one-tap "pause
everything" for the case that motivates it — a vacation hits every habit at once, and pausing
them one by one is exactly the friction that makes people skip it and eat the misses instead.

A paused period settles as `NOT_SCHEDULED`, which already carries no judgement: it neither
counts as a miss nor breaks a chain, and the chain continues straight across the gap. The
streak is not inflated either — paused periods are dropped from the count rather than
credited, so a fortnight away neither costs you the chain nor pretends you kept it.

Two asymmetries are deliberate:

- **Work actually done during a pause still counts.** A workout you managed on holiday earns
  its mark. Pausing suspends the habit; it never confiscates a period you already earned.
- **A negative habit gets no free credit.** An untouched day on a negative habit is normally
  a success, so applying the ordinary rule would hand out a spotless streak for every day of
  a pause. A pause suspends a habit; it does not perform it.

A weekly habit paused for part of a week has its goal scaled to the days left: the target times
the live days over seven, rounded down, and never below one. A 5x habit with 3 live days asks
for 2, and that is the number the home screen, widget and reminders all show. Reaching it earns
the week; falling short is not a miss, so the week renders as a dash. A negative habit keeps its
whole allowance, and a week paused end to end keeps its full quota.

Pauses are stored as a history of `(habit, start, end)` rather than two columns on the habit.
Clearing them when a pause ended would retroactively turn those days back into misses and
could break a chain that was never actually broken — last summer's holiday has to keep
rendering as dashes forever.

## Clusters

Habits can be grouped into clusters of your own: "Personal hygiene", "House cleaning". Once any
habit is in one, the home screen shows clusters instead of Daily and Weekly, with everything
unassigned under "Other". A habit is in at most one.

**Clusters are folded every time the app is opened.** What you unfold stays open until you leave
the app, and is deliberately not remembered. Each header says what is still to do inside it
("2 to do today, 1 this week"), so a folded cluster tidies without hiding. Today and this week
are counted apart because a weekly habit is not late until Sunday.

Make them from Settings > Manage clusters or straight from the habit form. To move a habit, hold
its card and drop it on another cluster's header, or on the tray that appears during the drag,
which also lists clusters with no habits in them yet. Holding a card near the top or bottom
scrolls the list, so one drag can cover its whole length. The pause picker can tick a whole cluster.

Clusters are presentation only. Nothing about how a habit is judged depends on one, and deleting
a cluster just moves its habits to "Other". Their colours avoid the mosaic's green, amber and
red, so a cluster never looks like it is reporting a result.

The stats screen can be narrowed to one cluster, and compares them: average consistency and its
change on the period before, how often everything due in a cluster got done ("clean sweeps"), and
the habit that most drags a cluster down. A habit brings its whole history to whichever cluster
it is in now.

## Cell states

| State | Drawn as | Meaning |
| --- | --- | --- |
| `DONE` | solid | a good period |
| `MISSED_ONCE` | hollow outline | one miss, chain intact — deliberately quiet |
| `BROKEN` | solid warning colour | second consecutive miss, or any miss when strict |
| `NOT_SCHEDULED` | faint dash | carries no judgement |
| `PENDING` | thin outline | the current period, still open |

A period settles **early** once its outcome is determined: completing a positive habit
turns today solid immediately (that is the reward), and a slip marks a negative habit
immediately. A period is `PENDING` only while genuinely open.

## Home-screen widget

Today's habits on the launcher, tickable without opening the app — which is closer to the
moment you actually decide than anything inside it. The tile carries the same meaning as a
mosaic cell, so the widget reads as a slice of the app rather than a second visual language.

**Positive habits are tappable; negative habits are not.** A negative habit needs no daily
action — a clean day is the default and you only ever log slips — so the only thing a tap
could do there is record one. A pocket tap that silently breaks a strict chain is worse than
having to open the app to admit a slip, and a widget has nowhere to put a confirmation.

Widgets render as `RemoteViews` in the launcher's process, so no Room `Flow` reaches them and
refreshes have to be pushed. Two things push: `HabitRepository`'s change hook after any write,
and `HabitWidgetReceiver` on the clock broadcasts, since nothing writes to the database at
midnight but yesterday's ticks stop being today's. `updatePeriodMillis` is deliberately 0 —
its floor is 30 minutes and it wakes the device to do nothing useful.

## Architecture

```
domain/     Pure Kotlin. No Android, no database, no clock.
            Model.kt         Habit, Entry, Cell, HabitStats
            HabitEvaluator   entries -> evaluated Timeline
            Timeline         the evaluated history; slice it, never re-evaluate

data/       Room. Entities, DAO, repository, domain <-> entity mapping.

ui/         Compose. One ViewModel per screen, unidirectional state.
            components/      MosaicStrip, YearMosaic, QuotaPips
            home/            the check-off screen
            detail/          year heatmap and stats
            edit/            create and edit habits
            clusters/        create, order, fill and delete clusters
            stats/           aggregates across habits and clusters

notify/     AlarmManager reminders and their boot restore.

widget/     Glance home-screen widget. Renders to RemoteViews in the launcher's
            process, so it shares the domain layer and nothing else.
```

**`HabitEvaluator.timeline()` evaluates a habit's entire history, and every view is a slice
of that one result.** This is load-bearing, not an optimisation: the never-miss-twice rule
is order-dependent, so evaluating a visible window directly would restart the miss counter
at the window's left edge and paint a broken chain as merely amber. Slice with
`Timeline.since()` or `Timeline.between()`; never re-evaluate a sub-range.

Because the domain layer takes `today` as a parameter and never reads the clock, every
rollover rule is testable without mocking time.

## Your data

Everything lives in one SQLite database on the device. The app has no `INTERNET`
permission, so it cannot send your habits anywhere itself.

It does opt into **Android's backup**, which is a platform feature rather than something
the app runs: the system copies the database to your Google account, and restores it when
you set up a new phone. This is deliberate — the app is the only copy of your history, and
without it a lost phone loses everything.

The trade-off is real and worth stating plainly: a habit tracker can hold private material,
and backup means an encrypted copy sits in Google Drive rather than only on your device.
Exactly what is included is spelled out in
[`data_extraction_rules.xml`](app/src/main/res/xml/data_extraction_rules.xml) (Android 12+)
and [`backup_rules.xml`](app/src/main/res/xml/backup_rules.xml) (Android 11 and below) —
the habit database and nothing else.

To make the app genuinely device-only, set `android:allowBackup="false"` in
[`AndroidManifest.xml`](app/src/main/AndroidManifest.xml). Uninstalling then destroys your
history permanently.

## Database migrations

The database holds your whole history, and Android's backup restores that same database
rather than rebuilding it from anywhere — so a bad migration corrupts the backup too.
Destructive fallback is therefore deliberately never enabled: a missing migration must fail
loudly in testing rather than quietly wipe months of tracking on a real device.

To change the schema:

1. Edit the entities and bump `HabitDatabase.VERSION`.
2. Add a `Migration(n, n + 1)` to `HabitDatabase.MIGRATIONS` with the SQL.
3. `MigrationTest` fails until the committed schema JSONs and the SQL agree.

Write the test to assert that *existing rows survive*, not merely that the new column or
table exists. The real risk in an additive migration is damage in passing, and there is no
server to re-sync from if it happens.

The exported schemas under `app/schemas` are committed precisely so the migration test has
something to diff against. Do not delete them.

## Installing on a phone

There is no Play Store listing. You build the APK and side-load it over USB:

```bash
./gradlew installRelease
```

Updating is the same command, and your history is preserved in place.

Release builds are signed with a dedicated key, configured per machine via a gitignored
`keystore.properties`. Without it the build still succeeds but produces an *unsigned* APK —
deliberately, since silently falling back to the debug key yields something that installs
fine and can never be updated afterwards.

That key is the one unrecoverable artifact here. Android refuses to update an app signed by
a different key, and the only way past that is an uninstall that wipes the database.

[**docs/INSTALLING.md**](docs/INSTALLING.md) covers all of it: phone setup, signing setup,
first install, updating, safeguarding the key, copying the database off a debug build, and
what the common `INSTALL_FAILED_*` errors mean.

## Building

Requires JDK 17 and the Android SDK. Neither is committed. The SDK is located via
`ANDROID_HOME`; there is no `local.properties` (Android Lint objects to it, and it is
machine-specific anyway).

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`minSdk` 26, `compileSdk`/`targetSdk` 37. AGP 9 applies the Kotlin Android plugin itself,
so the build script must **not** apply `org.jetbrains.kotlin.android` — doing so fails.

### Checks

```bash
./gradlew ktlintFormat            # auto-fix formatting
./gradlew ktlintCheck             # formatting
./gradlew detekt                  # static analysis
./gradlew testDebugUnitTest       # domain unit tests
./gradlew lintDebug               # Android Lint, warnings are errors
./gradlew connectedDebugAndroidTest   # migration tests, needs a device
```

CI runs all of these on every push and PR to `main` and uploads the reports and debug APK.
The instrumentation job boots an API 35 emulator and is gated to `main`, so PR feedback
stays fast.

Enable the pre-commit hook (ktlint + detekt on Kotlin changes) once per clone:

```bash
git config core.hooksPath .githooks
```

## Known limitations

- **Reminders are inexact alarms.** A nudge is worth nothing extra at exactly 07:00 versus
  07:12, and this avoids the exact-alarm permission and is much kinder to the battery.
- **No UI tests.** The domain layer is thoroughly unit-tested and migrations are covered on
  device, but the Compose screens are verified by eye rather than automatically.
- **No manual export.** Android's backup covers device loss and phone-to-phone transfer,
  but there is no way to get your history out as a file you own.
