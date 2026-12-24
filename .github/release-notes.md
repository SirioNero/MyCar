myCar 0.8.4: notifications you can read while myCar keeps your yes, and Roger in the status bar.

## Car audio
- With "Remember my choice" keeping Android's yes after the drive ("4 hours after the drive", or "Until the phone restarts", the default), from Android 16 Android's question now offers to share one app. Any app will do: the question speaks of that app alone, but the car still gets the sound of every app on the phone, and notifications keep showing what they say. Until now the entire screen was shared, and from Android 15 Android hid what notifications say for as long as the yes was kept.
- It takes 3 taps instead of 1: myCar's note ("Android will ask what to share", Next), Android's question with "Share one app" already picked (Next), then any app in the list, which Android opens. With "Until the phone restarts" that happens once after each restart.
- With "During the drive", and on Android 15 and earlier, the question stays as it was: the entire screen, one tap.
- With the one-time adb permission (in "How to connect") and myCar able to ask over the lock screen (myCar's accessibility service on, or a car allowed to connect by itself), every drive gets a new yes with no tap and no unlock. So the yes is now kept only around the drive, whatever "Remember my choice" says, and a line under the setting says so; outside the drive, notifications show what they say. Without the accessibility service or such a car, the kept yes is what starts the sound with the phone in your pocket, so it stays as you chose.
- If the car gets no sound after you share one app, Stop in myCar's notification ends the yes, and the next time you can choose the entire screen. "How to connect" says so.
- If Android refuses the capture's service the microphone (as Android 15 does with one app shared), the service now starts without it, with a line in the log, instead of closing myCar.
- The red sign of a shared screen is Android's own: it stays while a yes is kept.

## Status bar
- myCar's notifications (the drive, the car's audio and the yes kept, the position during a drive, the phone's screen shared) have the Roger icon.
- From Android 16 the drive's notification asks Android to promote it while the car shows myCar. Android 17 then shows Roger in a chip next to the clock, hidden while myCar is on the phone's screen and while the phone is locked. The chip can be turned off in myCar's notification settings.

## Checked
- Built and unit-tested in CI.
- In CI's emulator, with myCar not holding the permission that keeps notifications visible, and a test app that plays a tone and posts a message:
  - Android 17: with "During the drive", the entire screen with one tap, and the message's text hidden while the yes is kept. With "Until the phone restarts", myCar's note, then one app in 3 taps: the tone's sound captured, the message's text shown (also after closing the app that was shared), and the next drive, with the phone locked by a PIN, starting with no question.
  - Android 16: with one app shared, the same (sound captured, text shown, the next drive with no question).
  - Android 15: the entire screen in both cases, one tap. With one app forced, the capture's service started without the microphone, and myCar kept running.
  - Roger on Android 17, at a phone's size: the chip next to the clock during a drive, also next to the red sign with the car's sound through myCar; with the yes kept and no drive, only the red sign. On Android 17 the small icons of myCar's silent notifications don't show in the status bar. On Android 16's emulator the chip's feature is off: no chip.
- Not tried: on a real phone, on GrapheneOS, in a car; with real sound (the emulator plays none); the chip on a real Android 16 phone; the assistant with the phone locked after the capture's service started without the microphone.
