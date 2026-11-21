# TaskPulse - Implementation Tasks

Based on the codebase at commit `59c0684` ("implement the common backend features...").
Every task names the file it belongs in. **[EDIT]** = your existing file, **[NEW]** = a file to create.

---

## 0. Rules every task must follow (from the proposal)

- **Same task for all 3 mechanisms.** AlarmManager, WorkManager and the foreground service must all
  call the *same* function (`TaskRepository.recordExecution(...)`, see C8). No mechanism does anything extra.
- **Timing clock.** All timing (t0, scheduled time, actual time) uses `SystemClock.elapsedRealtime()`.
  It keeps counting while the phone sleeps. `System.currentTimeMillis()` is stored only for readability.
- **Target grid.** Target n = `t0 + n x 15 min` (n = 1, 2, 3...).
- **Insert, never update.** Every execution adds a new `TaskRecord` row. This is the only way to see
  *extra runs* (2 runs in one slot) and *empty slots* (no run in a slot).
- **One mechanism at a time.** "Stop" must cancel **all three** mechanisms, not only the selected one.
- **Survive process death.** The app process can be killed between runs, so the experiment id and t0
  must be read from Room. Never keep them only in memory or in the ViewModel.

---

## 1. Issues in the current codebase

| # | File | Issue | What to do |
|---|------|-------|------------|
| 1 | `data/TaskRepository.kt` | `createExperiment` uses `System.currentTimeMillis()` and `+ 60_000L` | Use `elapsedRealtime()` and the 15-min grid (C8) |
| 2 | `data/TaskRecord.kt` | One row with `status = "PENDING"` that is updated later can't show extra runs or empty slots | One row per event (C3) |
| 3 | `ui/experiment/ExperimentViewModel.kt` | `scheduleTask` only logs. A plain `ViewModel` has no `Context`, so it can't open the database | Use `AndroidViewModel(application)` or a ViewModel factory (C11) |
| 4 | `ui/experiment/ExperimentScreen.kt` | `var expanded` is unused | Delete it |
| 5 | `ui/experiment/ExperimentScreen.kt` | The dropdown shows raw enum names (`ALARM_MANAGER`) | Add a `label` to the enum (C1) |
| 6 | `ui/experiment/ExperimentScreen.kt` | "Device Conditions" is hard-coded text | Show real values (C7, C12) |
| 7 | `ui/experiment/ExperimentScreen.kt` | There is no Stop button and no Export button | Add both (C12) |
| 8 | `data/TaskPulseDatabase.kt` | `exportSchema = false`, but `build.gradle.kts` sets `room.schemaLocation` | Pick one. If you keep the ksp arg, set `exportSchema = true` and commit `app/schemas/` |
| 9 | `AndroidManifest.xml` | `.receiver.TaskAlarmReceiver` is registered but the class is empty | Implemented in A2 |
| 10 | `app/build.gradle.kts` | `work-runtime-ktx` is in the version catalog but not added | Added in W1 |
| 11 | Project root | `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar` are missing | Android Studio > Terminal: `gradle wrapper`, or copy them from a new project |
| 12 | `ui/experiment/ExperimentScreen.kt` | Leftover `//add here` comment | Remove it |

---

## 2. Common part (do this before any mechanism)

### C1 [EDIT] `core/Type.kt`
- [ ] Add a display `label` to `SchedulerType` ("AlarmManager", "WorkManager", "Foreground service").
- [ ] Add `enum class DeviceState`: `S1_ACTIVE`, `S2_NATURAL_IDLE`, `S3_FORCED_DOZE`.
- [ ] Add `enum class PhoneId`: `A` (Galaxy M02s, Android 12) and `B` (Galaxy A12, Android 13).
- [ ] Add `enum class BatterySetting`: `DEFAULT`, `UNRESTRICTED` (the twist).

### C2 [EDIT] `core/ExperimentConfig.kt`
Add the fields the proposal varies or records:
- [ ] `deviceState: DeviceState`
- [ ] `phone: PhoneId`
- [ ] `batterySetting: BatterySetting`
- [ ] `repetition: Int` (1-3)
- [ ] `durationMinutes: Int` (60 for S1/S3, 120 for S2, 480 overnight)
- [ ] `intervalMinutes: Int = 15`
- [ ] `taskName`: keep it as a free label, or remove it. Every run does the same task, so it isn't an experiment variable.

### C3 [EDIT] `data/TaskRecord.kt`
One row = one **event**. `status` tells you which kind of event:
- `STARTED`: written once at t0. It also keeps trials with zero runs in the data.
- `EXECUTED`: written on every run of the task.
- `STOPPED`: written when you press Stop.
- `TEST`: optional, for manual debug runs, which you exclude from the analysis.

| Field | Now | Change to |
|-------|-----|-----------|
| `id` | UUID | keep |
| `taskName` | String | keep as a label (or remove, see C2) |
| `schedulerType` | String | keep |
| `createdAt` | wall clock | keep: wall-clock time of the row (readability only) |
| `scheduledTime` | `createdAt + 60s` | target time on `elapsedRealtime`: `t0 + targetIndex x interval` |
| `actualExecutionTime` | null until run | `elapsedRealtime()` when the task ran |
| `executionDelayMillis` | null | `actualExecutionTime - scheduledTime` (= slot offset, 0-15 min) |
| `batteryPercentageBefore` | Int? | battery % at the run |
| `batteryPercentageAfter` | Int? | remove (not in the proposal), or keep if you want it |
| `screenState` | String? | "ON" / "OFF" |
| `batteryState` | String? | charging status + plug type (AC / USB / unplugged) |
| `status` | "PENDING" | `STARTED` / `EXECUTED` / `STOPPED` / `TEST` |

Add:

| New field | Type | Meaning |
|-----------|------|---------|
| `experimentId` | String | Groups all rows of one trial |
| `t0Elapsed` | Long | The trial's t0 (copy it onto every row, which makes the analysis easier) |
| `intervalMillis` | Long | 15 min, or a short test value |
| `targetIndex` | Int | Slot number: `floor((actual - t0) / interval)`. 0 = before the first target |
| `deviceState` | String | S1 / S2 / S3 |
| `phone` | String | A / B |
| `batterySetting` | String | DEFAULT / UNRESTRICTED |
| `repetition` | Int | 1-3 |
| `idleMode` | Boolean | deep Doze active |
| `lightIdleMode` | Boolean? | light Doze (Android 13+ only, null on Phone A) |
| `standbyBucket` | Int? | app standby bucket |
| `ignoringBatteryOptimizations` | Boolean | true = app is "Unrestricted" |
| `bootCount` | Int | a change during a trial means the phone rebooted, so discard that trial |

Compute `targetIndex`, `scheduledTime` and `executionDelayMillis` the **same way for all three
mechanisms** (the proposal's slot rule). The analysis then works out *time to next execution*,
empty slots and extra runs from these rows.

### C4 [EDIT] `data/TaskRecordDao.kt`
- [ ] Keep `insertTask` (used for every event).
- [ ] Add `getActiveExperiment(): TaskRecord?`: the newest `STARTED` row whose `experimentId` has no `STOPPED` row.
  Hint: `... WHERE status = 'STARTED' AND experimentId NOT IN (SELECT experimentId FROM task_records WHERE status = 'STOPPED') ORDER BY createdAt DESC LIMIT 1`
- [ ] Add `getRecordsForExperiment(experimentId): Flow<List<TaskRecord>>` for the live list.
- [ ] Add a suspend `getAllRecords(): List<TaskRecord>` for the CSV export.
- [ ] Optional: `countExecutions(experimentId): Int` for a run number.

### C5 [EDIT] `data/TaskPulseDatabase.kt`
- [ ] Changing `TaskRecord` changes the schema. Bump `version` to 2, **or** uninstall the app from both phones once.
- [ ] Use `fallbackToDestructiveMigration` only during development. Once real trials start, **never** let a schema change wipe the database.

### C6 [EDIT] `utils/TimeCalculator.kt` (currently empty)
- [ ] `targetTime(t0, interval, n)` = `t0 + n x interval`
- [ ] `slotIndex(actual, t0, interval)` = `(actual - t0) / interval`
- [ ] `slotOffset(actual, t0, interval)` = `(actual - t0) % interval`
- [ ] `nextTargetIndex(now, t0, interval)` = first target **after** now. Used by AlarmManager and the service so a late run never schedules a target in the past.
- [ ] `formatDuration(ms)` for the UI (e.g. `1:02:03`).

### C7 [NEW] `utils/DeviceStateReader.kt` (or put these functions in `TaskRepository`)
Read these values on every run, **clocks first**:

| Value | API | Note |
|-------|-----|------|
| elapsed time | `SystemClock.elapsedRealtime()` | read first |
| wall time | `System.currentTimeMillis()` | readability |
| deep Doze | `PowerManager.isDeviceIdleMode` | |
| light Doze | `PowerManager.isDeviceLightIdleMode` | API 33+ only, so guard with `Build.VERSION.SDK_INT` |
| screen | `PowerManager.isInteractive` | |
| standby bucket | `UsageStatsManager.appStandbyBucket` | API 28+, no permission needed |
| battery % | sticky `ACTION_BATTERY_CHANGED`: `EXTRA_LEVEL` / `EXTRA_SCALE` | `registerReceiver(null, IntentFilter(...))` on `applicationContext` |
| charging / plugged | `EXTRA_STATUS`, `EXTRA_PLUGGED` | `EXTRA_PLUGGED` respects `adb shell dumpsys battery unplug` |
| Unrestricted? | `PowerManager.isIgnoringBatteryOptimizations(packageName)` | checks the twist setting is really applied |
| power saving | `PowerManager.isPowerSaveMode` | should be off |
| boot count | `Settings.Global.BOOT_COUNT` | detects reboots |

### C8 [EDIT] `data/TaskRepository.kt`
Replace `createExperiment` with:
- [ ] `startExperiment(config): String`. Refuse if `getActiveExperiment()` returns a row. Otherwise t0 = `elapsedRealtime()`, insert a `STARTED` row and return the new `experimentId`.
- [ ] `recordExecution(source: SchedulerType)`: **the shared task.**
  1. Read the device state (C7).
  2. Load the active experiment. If there is none, log a warning and return.
  3. Compute `targetIndex`, `scheduledTime` and `executionDelayMillis` (C6).
  4. Insert an `EXECUTED` row.
  5. Return the active experiment (t0, interval) so AlarmManager and the service can work out the next target.
- [ ] `stopExperiment()`: insert a `STOPPED` row for the active experiment.
- [ ] Keep or adapt `getAllExperiments()` / `getExperiment()`, and add `getRecordsForExperiment(id)`.
- [ ] The receiver, worker and service have no ViewModel, so they create the repository themselves:
  `TaskRepository(TaskPulseDatabase.getDatabase(context).taskRecordDao())`.

### C9 [NEW] `utils/CsvExporter.kt` (or a function in `TaskRepository`)
- [ ] Write all `TaskRecord` rows to a CSV, one column per field.
- [ ] Save to the public **Download/TaskPulse/** folder (MediaStore `Downloads`, Android 10+). A file inside the app's own storage is deleted by `adb shell pm clear`.
- [ ] Put the phone model and a timestamp in the file name so the files from the two phones don't overwrite each other.

### C10 [EDIT] `scheduler/TaskScheduler.kt`
`schedule(taskId, scheduledTime)` only fits a single one-shot task. All three mechanisms repeat, so change it to:
- [ ] `schedule(experimentId: String, t0Elapsed: Long, intervalMillis: Long)`: start repeating.
- [ ] `cancel()`: cancel everything this mechanism scheduled. It must be safe to call when nothing is scheduled.
- [ ] Add a way to get the implementation for a `SchedulerType` (a `when` in the ViewModel, or a function in this file).

### C11 [EDIT] `ui/experiment/ExperimentViewModel.kt`
- [ ] Extend `AndroidViewModel(application)`. The default `viewModel()` supports it, so it can create `TaskRepository`.
- [ ] `startExperiment(config)`: cancel **all 3** schedulers, then `repository.startExperiment(config)`, then `scheduler(config.schedulerType).schedule(...)`.
- [ ] `stopExperiment()`: cancel **all 3** schedulers, then `repository.stopExperiment()`.
- [ ] `exportCsv()`, `refreshDeviceState()`.
- [ ] Expose as `StateFlow`: the active experiment, its records, the current device state, and a message for errors or "exported to ...".

### C12 [EDIT] `ui/experiment/ExperimentScreen.kt`
- [ ] Dropdowns (`GenericDropdown`) for device state, phone, battery setting, repetition and duration, using readable labels.
- [ ] Replace the hard-coded "Device Conditions" text with real values (C7) and a Refresh button.
- [ ] Warnings before starting: battery 80% or below, phone plugged in (except S3), battery setting not matching `isIgnoringBatteryOptimizations`, power saving on.
- [ ] While an experiment is active: show t0, time since t0, next target countdown and number of executions, plus **Stop** and **Export** buttons.
- [ ] If you use `collectAsStateWithLifecycle`, add `lifecycle-runtime-compose` with `version.ref = "lifecycle"`. **Do not** pick a newer version, or you'll get the AGP 9.1 / compileSdk 37 error again.

### C13 [EDIT] `ui/history/HistoryScreen.kt`, `HistoryViewModel.kt`, `ui/components/TaskCard.kt`
- [ ] Live list of the experiment's rows (newest first), one `TaskCard` each: slot number, offset, Doze yes/no, screen, battery %.
  This is the "app logging runs live" demo deliverable.
- [ ] `MainActivity` only shows `ExperimentScreen` now. Add navigation (`navigation-compose` is already a dependency), or show the list on the Experiment screen.

### C14 Common part is done when
- [ ] You can start an experiment, and a `STARTED` row appears with t0.
- [ ] A temporary debug button calling `recordExecution(...)` (status `TEST`) adds rows with real device values.
- [ ] Stop adds a `STOPPED` row, and you can't start a second experiment while one is active.
- [ ] The export CSV appears in Download/TaskPulse/ and opens correctly in Excel.

---

## 3. Mechanism A - AlarmManager

**Files:** [EDIT] `scheduler/AlarmScheduler.kt`, [EDIT] `receiver/TaskAlarmReceiver.kt`.
The manifest already has the receiver (`exported="false"`), `SCHEDULE_EXACT_ALARM` and `WAKE_LOCK`.

### A1 Decide which AlarmManager call to use (write it in the report)

| Call | Behaviour in Doze | Use? |
|------|-------------------|------|
| `setRepeating` | Not exact (since API 19), held back until Doze maintenance windows | No |
| `setExact` | Exact while awake, but doesn't fire in Doze | Possible |
| `setExactAndAllowWhileIdle` | Fires in Doze, but at most about once per 9 min per app | **Recommended** |
| `setAlarmClock` | Wakes the device out of Doze; practically exempt | No (unrealistic) |

Use the `ELAPSED_REALTIME_WAKEUP` clock type, which matches the timing clock.

### A2 Tasks
- [ ] `AlarmScheduler.schedule(...)`: set **one** alarm for the first target (`t0 + 1 x interval`), with a `PendingIntent` to `TaskAlarmReceiver`. Use an explicit intent, `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT` and a fixed request code so `cancel()` finds it.
- [ ] Before scheduling, check `alarmManager.canScheduleExactAlarms()` (API 31+). If it returns false, open `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`.
- [ ] `TaskAlarmReceiver.onReceive`: call `goAsync()`, then in a coroutine `recordExecution(ALARM_MANAGER)`. If the experiment is still active, schedule the **next** alarm at `nextTargetIndex(now)` (from C6). Call `pendingResult.finish()`. Keep it under ~10 s.
- [ ] `AlarmScheduler.cancel()`: `alarmManager.cancel(samePendingIntent)`.

### A3 Things to know
- Only one alarm is pending at a time, so AlarmManager produces no extra runs. Empty slots are possible.
- Force stop and reboot delete alarms. Don't add a `BOOT_COMPLETED` receiver, because a reboot invalidates the trial anyway.
- A 1-min test interval works for alarms, but the Doze limit (~9 min) applies.
- Check pending alarms: `adb shell dumpsys alarm | findstr taskpulse`

---

## 4. Mechanism W - WorkManager

**Files:** [EDIT] `app/build.gradle.kts`, [NEW] `worker/TaskWorker.kt`, [NEW] `scheduler/WorkManagerScheduler.kt`.

### W1 Tasks
- [ ] `app/build.gradle.kts`: add `implementation(libs.androidx.work.runtime.ktx)`. It's already in the catalog as `work = "2.9.1"`; don't upgrade it.
- [ ] `TaskWorker` (`CoroutineWorker`): `recordExecution(WORK_MANAGER)`, then return `Result.success()`. Add no constraints.
- [ ] `WorkManagerScheduler.schedule(...)`: `PeriodicWorkRequestBuilder<TaskWorker>(15, TimeUnit.MINUTES)` plus `enqueueUniquePeriodicWork("taskpulse_periodic", ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)`.
- [ ] `WorkManagerScheduler.cancel()`: `cancelUniqueWork("taskpulse_periodic")`.
- [ ] The worker reads the active experiment from the database (C4). It doesn't need input data.

### W2 Decisions (write them in the report)
- **Initial delay.** Without one, the first run happens right after Start (slot 0). With `setInitialDelay(15, MINUTES)`, the first run aims at target 1 like the other mechanisms. *Recommended: set the initial delay.*
- **Flex interval.** Without a flex interval, the run can happen anywhere inside each 15-min period. Keep the default and report it.

### W3 Things to know
- 15 min is the **minimum** repeat interval, so you can't test with 1 min.
- WorkManager runs through JobScheduler, so the standby bucket and Doze maintenance windows affect it. That's part of what you measure.
- Intervals count from the previous run, so drift is expected (the drift metric).
- `pm clear` also deletes WorkManager's own database. After a force stop, WorkManager reschedules the work when the app is opened, so always `cancel()` explicitly.
- Check jobs: `adb shell dumpsys jobscheduler | findstr taskpulse`

---

## 5. Mechanism F - Foreground service

**Files:** [NEW] `service/TaskForegroundService.kt`, [NEW] `scheduler/ForegroundServiceScheduler.kt`, [EDIT] `AndroidManifest.xml`.

### F1 Manifest
- [ ] Permissions: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` (or `_DATA_SYNC`, see F2) and `POST_NOTIFICATIONS`.
- [ ] `<service android:name=".service.TaskForegroundService" android:exported="false" android:foregroundServiceType="specialUse">` with a
  `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Research: periodic timing measurement"/>` inside it.

### F2 Decisions (write them in the report)
- **Service type.** `targetSdk = 35` requires one. `specialUse` describes this app honestly; `dataSync` also works. Neither has time limits on Android 12/13.
- **Wake lock** (the key decision):
  - *With* a `PARTIAL_WAKE_LOCK` held for the whole trial, the CPU never sleeps, so runs stay on time even in Doze. Wake locks held by apps with a foreground service still work in Doze. Battery use is higher.
  - *Without* a wake lock, the wait (`delay` / `Handler`) uses a clock that **stops in deep sleep**, so a run only happens when something else wakes the CPU.
  - Pick one and state it. If you use the wake lock, give it a timeout of the trial duration + 15 min + a margin.

### F3 Tasks
- [ ] `ForegroundServiceScheduler.schedule(...)`: `ContextCompat.startForegroundService(...)`. Call it from the Start button while the app is on screen, because Android 12+ blocks starting it from the background.
- [ ] `onCreate`: create a notification channel (low importance), then `ServiceCompat.startForeground(...)` within 5 s.
- [ ] Loop in a coroutine scope that is cancelled in `onDestroy`:
  1. Read the active experiment from the database.
  2. Wait until `nextTargetIndex(now)`, computing each wait from **t0** rather than a fixed 15-min delay, so errors don't add up.
  3. `recordExecution(FOREGROUND_SERVICE)`.
  4. Repeat.
- [ ] Return `START_STICKY` from `onStartCommand`. If the system restarts the service, the intent is null, so read the experiment from the database.
- [ ] `ForegroundServiceScheduler.cancel()`: `stopService(...)`. `onDestroy` cancels the scope, releases the wake lock and removes the notification.
- [ ] Android 13 (Phone B): ask for `POST_NOTIFICATIONS` before the first start. Phone A (Android 12) doesn't need it.

### F4 Things to know
- Check it's running: `adb shell dumpsys activity services com.taskpulse.app`
- Check the wake lock: `adb shell dumpsys power | findstr -i taskpulse`
- Force stop kills it. Samsung may show an "app using battery" notice.

---

## 6. Running trials (ADB)

- **S1:** screen timeout at max, app open, unplugged, no touching.
- **S2:** unplugged, screen off, phone still on the table. Check the logged `idleMode` column afterwards; connecting USB to check live would charge the phone.
- **S3:**
  ```
  adb shell dumpsys battery unplug
  adb shell dumpsys deviceidle force-idle
  ... trial ...
  adb shell dumpsys deviceidle unforce
  adb shell dumpsys battery reset
  ```
- **Twist (Phone B):** Settings > Apps > TaskPulse > Battery > Unrestricted. Check that `ignoringBatteryOptimizations = true` in the rows.
- **Between trials:** export the CSV **first**, then `adb shell pm clear com.taskpulse.app`.
- **Standby bucket:** `adb shell am get-standby-bucket com.taskpulse.app`

---

## 7. Suggested order

1. Section 1 fixes.
2. C1-C9 (data, timing, device state, export).
3. C10-C13 (scheduler interface, ViewModel, UI).
4. C14 check with the debug button.
5. A (AlarmManager), then a short S1 + S3 test.
6. W (WorkManager), then a short test (15 min minimum).
7. F (foreground service), then a short test.
8. Pilot: one trial per mechanism on both phones, then start the 54 real trials.
