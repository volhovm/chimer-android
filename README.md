# Chimer

A meditation bell that rings at set times, for example at 09:00 on weekdays and at 22:00 every day. The bell rings 1, 2 or 3 times. It does not need attention: you do not stop or snooze it.

- The bell uses the alarm stream. The alarm volume controls it, and it rings in silent mode.
- The bell plays over music. Android 15 does not let the app make other audio quieter when an alarm starts the bell.
- Each chime has an exact alarm, so the bell rings on time when the phone sleeps.
- After a reboot, an update or a change of the clock or the time zone, the app sets all alarms again. A chime that was missed while the phone was off does not ring later.
- A force stop clears the alarms. Open the app once after a force stop: it sets all alarms again.

## Development

All tools come from the Nix flake: JDK 17, Gradle, the Android SDK and `adb`.

```sh
nix develop
gradle testDebugUnitTest      # unit tests of the schedule logic (Chime)
gradle installDebug           # build and install on the connected phone
```

## How it works

| File | Function |
|---|---|
| `Chime.kt` | Pure logic: the next ring time, and the storage format |
| `Scheduler.kt` | Stores the chimes and sets one exact alarm for each chime |
| `ChimeReceiver.kt` | Rings the bell when an alarm comes, and sets the next alarm. Sets all alarms again after a reboot or a clock change. |
| `BellService.kt` | Foreground service that plays the bell. The strikes are 5 seconds apart. |
| `MainActivity.kt` | The list of chimes |

The bell sound is `app/src/main/res/raw/bell.mp3`.
