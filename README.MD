# TickTock Widget

[![Maven Central](https://img.shields.io/maven-central/v/com.alimuzaffar.lib/ticktock?label=Maven%20Central)](https://central.sonatype.com/artifact/com.alimuzaffar.lib/ticktock)

A ring that counts down or up to a time, with text in the middle, for Jetpack Compose and for XML
layouts.

![Two countdowns and two clocks](docs/demo.gif)

- One turn of the ring every minute, or one turn for the whole time.
- Shows any text you want, made as large as fits in the ring.
- Only draws when something visibly changes, and does nothing at all while it is not visible.
- Works on Android 6.0 (API 23) and later.

## Setup

Add the one that fits your app:

```kotlin
dependencies {
    // For Jetpack Compose
    implementation("com.alimuzaffar.lib:ticktock-compose:2.0.1")

    // Or for XML layouts
    implementation("com.alimuzaffar.lib:ticktock:2.0.1")
}
```

You do not need to `exclude` anything. The library for XML layouts only needs the Kotlin standard
library, the one for Compose also needs Compose UI. Neither is part of these libraries, they are
only listed as dependencies. Gradle adds a single copy of each to your app, in the newest version
that anything in the app asks for.

## Compose

```kotlin
val end = rememberSaveable { System.currentTimeMillis() + 5 * 60_000 }

TickTock(
    endTime = end,
    text = { remaining -> DateUtils.formatElapsedTime(remaining / 1000) },
)
```

| Parameter | | Default |
| --- | --- | --- |
| `endTime` | when the countdown ends, as in `System.currentTimeMillis()` | |
| `startTime` | makes the ring take the time from here to `endTime` for one turn | one turn every minute |
| `isRunning` | `false` stops the ring and the text, `true` continues with the time left until `endTime` | `true` |
| `isCounterClockwise` | the dot moves counterclockwise and the ring fills, instead of emptying | `false` |
| `text` | returns the text for the remaining milliseconds | no text |
| `textStyle` | | the color of the filled ring |
| `isTextFitted` | make the text as large as fits in the ring | `true` |
| `fillRingColor`, `emptyRingColor`, `middleColor` | | blue, white, transparent |
| `ringThickness`, `dotRadius` | | `3.dp`, `6.dp` |

In UI tests the ring only moves while `mainClock.autoAdvance` is `false`, like any endless
animation, so that tests do not wait for the end of the countdown.

## XML

```xml
<com.alimuzaffar.lib.widgets.TickTockView
    android:id="@+id/countdown"
    android:layout_width="200dp"
    android:layout_height="200dp"
    app:tickCircleDuration="total_time"
    app:tickMiddleColor="#333333"
    app:tickTextColor="#CCCCCC" />
```

| Attribute | | Default |
| --- | --- | --- |
| `tickCircleDuration` | `minute` for one turn every minute, `total_time` for one turn from start to end | `minute` |
| `tickMoveCounterClockwise` | the dot moves counterclockwise and the ring fills, instead of emptying | `false` |
| `tickText` | text to show if there is no listener | |
| `tickTextColor` | | blue |
| `tickAutoFitText` | make the text as large as fits in the ring | `true` |
| `tickTextSize` | text size if `tickAutoFitText` is `false` | 80 pixels |
| `tickFillRingColor`, `tickEmptyRingColor` | | blue, white |
| `tickMiddleColor` | | transparent |
| `tickRingThickness`, `tickDotRadius` | | `3dp`, `6dp` |

```kotlin
override fun onStart() {
    super.onStart()
    countdown.setOnTickListener { remaining -> DateUtils.formatElapsedTime(remaining / 1000) }
    countdown.start(startTime, endTime) // Calendars. Leave out startTime for one turn a minute.
}

override fun onStop() {
    super.onStop()
    countdown.stop()
}
```

To count up, show something else than the remaining time, such as the time of day or
`total - remaining`, and set `tickMoveCounterClockwise`.

## Good to know

- The time left is worked out once, when the countdown starts. If the clock of the device is changed
  after that, the countdown goes on as before.
- Your function for the text is called for every frame while the ring moves visibly, as it does with
  one turn a minute, and otherwise ten times a second. Nothing is measured or drawn again until it
  returns another text.
- Screen readers read the text, or the remaining time if there is none, when the user moves to the
  widget. They do not announce every change.
- When animations are turned off in the system settings, the ring moves once a second.
- The ring turns the same way in right to left languages, like the hands of a clock.

## Upgrading from 1.x

- The library is now `com.alimuzaffar.lib:ticktock`. In layouts and imports, replace the old package
  name of `TickTockView` with `com.alimuzaffar.lib.widgets`.
- The minimum is now API 23, it was 15. AppCompat is no longer needed.
- `wrap_content` gives a ring with a radius of 100dp, or a square if the other side is fixed. It used
  to take all available space.
- The ring fits inside the padding, and inside the height as well as the width.
- The listener is not called while the view is not visible. It is called right away when the view
  becomes visible again. For slow rings it is called ten times a second instead of about 60.
- Fitted text is fitted again when its length changes or when it becomes too wide. Short text such as
  `5` no longer gets higher than the ring, other text is a little smaller, and a thick ring leaves
  less space.
- Text is centered by the height of its digits. Text with letters such as `g` used to be too low.
- A half transparent `tickMiddleColor` shows what is behind the view, no longer the colors of the ring.
- `stop()` leaves the ring as it is when `tickCircleDuration` is `total_time`.
- `start(endTime)` always turns once a minute. It used to remember the start time of an earlier
  `start(startTime, endTime)` that had not been stopped.
- `start` throws a `NullPointerException` for `null`, it was an `IllegalArgumentException`.

## Building

`./gradlew :app:installDebug` installs the demo app, which shows the Compose and the XML version.

`./gradlew test` also saves pictures of the widgets to `build/frames` in `ticktock` and
`ticktock-compose`. `./gradlew publishToMavenLocal` publishes to your machine, and
`./gradlew publishToMavenCentral` to Maven Central, which needs
[credentials and a signing key](https://vanniktech.github.io/gradle-maven-publish-plugin/central/).

## More widgets

These share a Maven group and can be used together in one app.

- [AnimatedEditText](https://github.com/alphamu/AnimatedEditText): text fields that animate the text as you type.
- [PinEntryEditText](https://github.com/alphamu/PinEntryEditText): a field for PINs and one-time codes.
- [FanMenu](https://github.com/alphamu/android-widget-fanmenu): a menu that opens like a fan.
- [ConnectPattern](https://github.com/alphamu/android-widget-connectpattern): dots to connect, like a lock screen pattern.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
