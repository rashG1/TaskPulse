# TaskPulse

TaskPulse is an Android app that measures **how late periodic background tasks run** on
real phones. It schedules the same short task every 15 minutes with one of three Android
scheduling mechanisms, records the intended and the actual time of every run together
with the device state, and exports the results as CSV for analysis.

Built for **CS4473 Mobile Computing, Option B: Background Tasks and Battery** (Group 9).

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/experiment-tab.png" width="280" alt="Experiment tab"></td>
    <td align="center"><img src="docs/screenshots/live-tab.png" width="280" alt="Live tab"></td>
  </tr>
  <tr>
    <td align="center"><b>Experiment tab</b><br>Configure and start a trial, export the data</td>
    <td align="center"><b>Live tab</b><br>Status of the current or last trial and every run</td>
  </tr>
</table>

## Research question

When a periodic task is scheduled every 15 minutes with **AlarmManager**, **WorkManager**
or a **foreground service**, how late does each run start after its target time, and how
many target times have no run at all, under three device states on two Samsung phones?

**Twist:** does Samsung's *Unrestricted* battery setting for the app change the result?

## Features

- Three scheduling mechanisms behind one common task, with exactly one active per trial
- Exact target times on a clock that keeps counting while the phone sleeps
  (`SystemClock.elapsedRealtime`)
- Device state recorded with every run: screen, Doze (deep and light), battery level,
  charger, standby bucket, battery-optimisation exemption, power saver and boot count
- Live tab that lists each run as it arrives, with its delay from the target
- Stop button that cancels all scheduled work, and a guard that blocks a second trial
  while one is running
- One-tap CSV export to `Download/TaskPulse/`

## How it works

Pressing **Schedule Experiment** writes a `STARTED` row and records the trial's start
time, *t*<sub>0</sub>. Target *n* is

```
T(n) = t0 + n × 15 min
```

At each target, the active mechanism calls the same task. The task reads the clock and
the device state and inserts one `EXECUTED` row into a Room table. Each trial ends with a
`STOPPED` row. Only the way the task is triggered differs:

| Mechanism | How the task is triggered | Entry point |
| --- | --- | --- |
| **AlarmManager** | One exact alarm per target with `setExactAndAllowWhileIdle`, allowed to wake the phone in Doze. When it fires, the task runs and the next alarm is set. A late alarm skips the targets it has missed instead of running them in a burst. | `scheduler/AlarmScheduler.kt` → `receiver/TaskAlarmReceiver.kt` |
| **WorkManager** | Unique periodic work every 15 minutes (the shortest period allowed), first run lined up with target 1. No constraints and no retries. The system decides when each run happens, and each run is matched to the 15-minute slot it started in. | `scheduler/WorkManagerScheduler.kt` → `worker/TaskWorker.kt` |
| **Foreground service** | A service with a visible notification waits until the next target, runs the task and repeats. Each wait is worked out from *t*<sub>0</sub>, so small errors do not add up. It holds **no wake lock**, so its timer stops while the CPU sleeps. | `scheduler/ForegroundServiceScheduler.kt` → `service/TaskForegroundService.kt` |

WorkManager and the foreground service keep watching for one extra interval, until
`t0 + duration + 15 min`, so a late last run is still recorded.

## Device states

| State | Setup |
| --- | --- |
| **S1** Active | Screen on (maximum timeout), app on screen, unplugged, no input |
| **S2** Natural idle | Screen off, unplugged, still on a table, so the phone enters Doze by itself |
| **S3** Forced Doze | Screen off, Doze forced over **wireless** adb (see [Forcing Doze](#forcing-doze-s3)) |

## Metrics

- **Time to next execution:** for each target, the time from the target to the first run
  at or after it. It can be longer than 15 minutes.
- **Missed target:** a target with no run within 15 minutes.
- Also counted: empty slots, extra runs per slot and drift between consecutive runs.

## Trial plan

| | |
| --- | --- |
| Design | 3 mechanisms × 3 device states × 3 repeats × 2 phones |
| Twist | S2 on Phone B with the Samsung battery setting on *Unrestricted* |
| Overnight | One long S2 run (5 to 8 h) per mechanism per phone |
| Length | S1 and S3: 60 min (4 targets). S2: 120 min (8 targets) |
| Interval | 15 min in every trial |

| Phone | Model | Android |
| --- | --- | --- |
| A | Samsung Galaxy M02s (SM-M025F) | 12 (API 31) |
| B | Samsung Galaxy A12 (SM-A127F) | 13 (API 33) |

## Getting started

### Requirements

- Android Studio (Ladybug or newer) with **JDK 17**
- Android SDK 35
- A phone running Android 7.0 (API 24) or later. The trials used Android 12 and 13.

### Build and install

```bash
git clone https://github.com/rashG1/TaskPulse.git
cd TaskPulse
./gradlew :app:assembleDebug     # build the APK
./gradlew :app:installDebug      # install it on the connected phone
```

Or open the project in Android Studio, let Gradle sync, and press **Run**.

### Permissions

| Permission | Why it is needed |
| --- | --- |
| `SCHEDULE_EXACT_ALARM` | Exact alarms for the AlarmManager mechanism. On Android 12 and later the app opens the system setting so you can allow it. |
| `POST_NOTIFICATIONS` | The foreground service notification. Requested before the first start on Android 13 and later. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Running the foreground service mechanism (`specialUse` type). |
| `WAKE_LOCK` | Used by AlarmManager and WorkManager to finish a run. The foreground service deliberately holds none. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Checking and recording the battery-optimisation exemption for the twist. |

## Running a trial

1. Charge the phone to 80 % or more, then unplug it. Turn on Wi-Fi, turn off mobile data
   and check the battery setting for the trial.
2. In the **Experiment** tab, set the schedule time (15 min), the experiment time,
   the mechanism, the device state and the repetition number.
3. Press **Schedule Experiment**, then put the phone in its state and leave it untouched.
4. Follow the runs in the **Live** tab during a demo, or check them after the trial.
5. When the trial has finished, press **Export CSV**. The file is saved as
   `Download/TaskPulse/TaskPulse_<model>_<yyyyMMdd_HHmmss>.csv`.

> Export the CSV **before** clearing app data. `adb shell pm clear com.taskpulse.app`
> deletes every stored row.

### Forcing Doze (S3)

Use **wireless** debugging. A USB cable charges the phone and keeps the CPU awake, so the
phone reports Doze while background work still runs on time.

```bash
adb pair <phone-ip>:<pairing-port>        # once, from Developer options > Wireless debugging
adb connect <phone-ip>:<port>

adb shell dumpsys alarm | grep -i wake    # check for Samsung wake-up alarms due soon
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle

# ... trial runs ...

adb shell dumpsys deviceidle > deviceidle_log.txt   # save the Doze state and history
adb shell dumpsys deviceidle unforce
adb shell dumpsys battery reset
```

Samsung services such as Find My Mobile set "wake from idle" alarms. Android will not
enter deep Doze while one is due within 30 minutes, and they can end forced Doze early.

### Unrestricted battery setting (twist)

On Phone B: **Settings › Apps › TaskPulse › Battery › Unrestricted**. Then check it:

```bash
adb shell dumpsys deviceidle whitelist | grep taskpulse
```

The exported rows should show `device_ignoringBatteryOptimizations = 1`.

## Record definitions

All data is stored in one Room table, `task_records` (entity `data/TaskRecord.kt`).
**One row is one event**, and `eventType` says which kind:

| Event | When it is written |
| --- | --- |
| `STARTED` | Once at *t*<sub>0</sub>, when the trial is scheduled. It also keeps trials with zero runs in the data. |
| `EXECUTED` | Every time the task runs. |
| `STOPPED` | When the trial ends, by itself or with the Stop button. |

The CSV export has one column per field, in the order below. Booleans are written as `1`
or `0`, and `null` values are left empty. All times are in milliseconds.

### Trial fields

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | String | Unique row ID (UUID) |
| `experimentId` | String | Groups all rows of one trial |
| `eventType` | String | `STARTED`, `EXECUTED` or `STOPPED` |
| `schedulerType` | String | `ALARM_MANAGER`, `WORK_MANAGER` or `FOREGROUND_SERVICE` |
| `condition` | String | Device state: `S1_ACTIVE`, `S2_NATURAL_IDLE` or `S3_FORCED_DOZE` |
| `repetition` | Int | Repeat number of the trial (1 to 3) |
| `createdAt` | Long | Wall-clock time the row was written (readability only) |
| `t0Elapsed` | Long | The trial's *t*<sub>0</sub> on `elapsedRealtime`, copied onto every row |
| `intervalMillis` | Long | Interval between targets (15 min = 900 000) |
| `durationMillis` | Long | Length of the trial |
| `targetIndex` | Int? | Target number *n* of the run. For WorkManager, the 15-minute slot the run started in: `(actual − t0) / interval`. Empty on `STARTED` and `STOPPED` rows. |
| `scheduledTime` | Long | Target time on `elapsedRealtime`: `t0 + targetIndex × interval` |
| `actualExecutionTime` | Long? | `elapsedRealtime()` when the task ran |
| `executionDelayMillis` | Long? | `actualExecutionTime − scheduledTime` |
| `scheduledAt` | String? | `scheduledTime` as readable local time (`yyyy-MM-dd HH:mm:ss`) |
| `actualAt` | String? | `actualExecutionTime` as readable local time |
| `status` | String | `ACTIVE` on the `STARTED` row, `PENDING` on other rows. Use `eventType` for analysis. |

### Device-state fields

Read at the moment each row is written, and stored with the `device_` prefix.

| Field | Type | Meaning |
| --- | --- | --- |
| `device_model` | String | Phone model, for example `SM-M025F` |
| `device_sdkInt` | Int | Android API level |
| `device_batteryPercentage` | Int? | Battery level (%) |
| `device_plugType` | String? | `UNPLUGGED`, `USB`, `AC` or `WIRELESS` |
| `device_screenState` | String | `ON` or `OFF` |
| `device_idleMode` | Boolean | Deep Doze active |
| `device_lightIdleMode` | Boolean? | Light Doze active. Android 13 and later only, so empty on Phone A. |
| `device_standbyBucket` | String? | App standby bucket: `ACTIVE`, `WORKING_SET`, `FREQUENT`, `RARE` or `RESTRICTED_OR_UNKNOWN` |
| `device_ignoringBatteryOptimizations` | Boolean | `1` when the app is exempt from battery optimisation (*Unrestricted*) |
| `device_powerSaveMode` | Boolean | Power saving on |
| `device_bootCount` | Int? | A change during a trial means the phone rebooted, so that trial is discarded |

## Project structure

```
app/src/main/java/com/taskpulse/app/
├── MainActivity.kt              App header and the two tabs (Experiment, Live)
├── core/                        Shared data classes and enums (ExperimentConfig, DeviceStateSnapshot, ...)
├── data/                        Room database, TaskRecord entity, DAO and TaskRepository
├── scheduler/                   AlarmScheduler, WorkManagerScheduler, ForegroundServiceScheduler
├── receiver/                    TaskAlarmReceiver (AlarmManager)
├── worker/                      TaskWorker (WorkManager)
├── service/                     TaskForegroundService (foreground service)
├── ui/
│   ├── experiment/              Experiment tab and the shared ExperimentViewModel
│   ├── live/                    Live tab: status panel and run list
│   ├── common/                  App header
│   ├── components/              Reusable dropdown and cards
│   ├── home/, history/          Earlier screens, not in the current navigation
│   └── theme/                   Material 3 theme
└── utils/                       CSV export, device-state reader, labels, permissions, time helpers
```

## Tech stack

| | |
| --- | --- |
| Language | Kotlin 2.0.21 with coroutines |
| UI | Jetpack Compose (BOM 2024.10.01), Material 3, Navigation 2.8.4, Lifecycle/ViewModel 2.8.7 |
| Storage | Room 2.6.1 (KSP) |
| Background work | AlarmManager, WorkManager 2.9.1, foreground service |
| Build | Android Gradle Plugin 8.7.3, JDK 17 |
| SDK levels | `compileSdk` 35, `targetSdk` 35, `minSdk` 24 |

## Team

| Member | Name | Index No |
| --- | --- | --- |
| Member 1 | Wijeratne E.N.K. | 220717C |
| Member 2 | Rathnayaka R.R.M. | 220523D |

## AI and source attribution

AI tools (ChatGPT, Claude Code and GitHub Copilot) and Android Developers documentation
examples were used during development. The full list of affected files and functions,
and the AI-usage log, are in
[AI_Usage_and_Source_Attribution.pdf](AI_Usage_and_Source_Attribution.pdf).
All measurements come from trials run on our own two phones.
