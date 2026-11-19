# TaskPulse

Measurement app for the Group 9 project: **Evaluating Background Task Execution Timing
Across Android Scheduling Mechanisms and Device States.**

One app, three scheduling mechanisms. Every 15 minutes the scheduled task reads the clock
and the device state and appends one row to the log. Only one mechanism is active per
trial; all scheduled work is cancelled between trials so the mechanisms cannot interfere.

## Team

| Member | Name | Index No |
| --- | --- | --- |
| Member 1 | Wijeratne E.N.K | 220717C |
| Member 2 | Rathnayaka R.R.M. | 220523D |

## Mechanisms

Version 1 implements **AlarmManager only**. WorkManager and the foreground service are
added once the AlarmManager path is logging correctly, so that the logging, timing and
storage code is proven before it is reused by the other two.

| Mechanism | Entry point | Status |
| --- | --- | --- |
| AlarmManager | `scheduler/AlarmScheduler.kt` -> `receiver/TaskAlarmReceiver.kt` | v1 |
| WorkManager | not yet added | planned |
| Foreground service | not yet added | planned |

## Device states

| State | Setup |
| --- | --- |
| S1 Active | Screen on (max timeout), unplugged, app in foreground, no user input |
| S2 Natural idle | Screen off, unplugged, stationary on a table so Doze engages on its own |
| S3 Forced Doze | Screen off, Doze forced through ADB over USB |

## Metrics

Primary metric is **time to next execution**: for each target time, the elapsed time from
that target to the first run at or after it. May exceed 15 minutes.

Also recorded: slot offset (0-15 min), extra runs per slot, empty slots, drift between
consecutive runs, idle mode, screen state, standby bucket, battery level, charging state.

Target time *n* is `t0 + n * 15 min`, measured on a clock that keeps counting while the
device sleeps. Wall-clock time is stored as well, for readability only.

## Trial plan

- 3 mechanisms x 3 states x 3 repeats x 2 phones = **54 trials**
- Plus 3 S2 trials on Phone B with the Samsung battery setting on **Unrestricted**
- Plus one overnight (~8 h) S2 trial per mechanism per phone
- S1 and S3 trials run 60 min (4 targets); S2 trials run 120 min (8 targets);
  each followed by 15 min of extra observation

## Devices

| Phone | Model | Android |
| --- | --- | --- |
| A | Samsung Galaxy M02s | 12 |
| B | Samsung Galaxy A12 | 13 |

Both phones run each trial at the same time.

## Build

Open the project in Android Studio and let it sync, or:

```
./gradlew :app:assembleDebug
```

Forcing Doze for an S3 trial:

```
adb shell dumpsys deviceidle force-idle
adb shell dumpsys deviceidle unforce
```
