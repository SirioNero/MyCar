myCar 0.8.3: the car's sound without a tap at every drive, a keyboard in your language, UK units.

## Car audio
- "Remember my choice" (in the car's Settings after "Car audio"; on the phone in Settings > Connection > Car audio). With the car's sound through myCar, Android asked to share the screen at every drive, and again whenever the car's Wi-Fi dropped. Now one tap is enough: myCar keeps Android's yes after the drive and uses it again, also with the phone locked.
- How long: until the phone restarts (the default), for 4 hours after the drive, or only during the drive (ten minutes past its end, for Wi-Fi drops and short stops).
- What it costs: while the yes is kept, Android shows that the screen is shared, and from Android 15 it hides what notifications say, as during any screen sharing. Nothing is recorded between drives. A notification says the yes is kept, with Stop.
- The yes ends when the phone restarts, when another app shares the screen, or with Stop: the next drive asks once. After a restart, a notification offers to answer the question at home.
- With every car on Bluetooth nothing is kept: no drive would use it.
- With the one-time adb permission (in "How to connect"), the question no longer waits for the phone to be unlocked: myCar takes Android's answer over the lock screen (issue #50). It needs myCar's accessibility service on, or a car allowed to connect by itself.

## Keyboard
- The car's keyboard has the letters of myCar's language: QWERTY, QWERTZ (ü ö ä ß), AZERTY, Italian, Spanish (ñ), Portuguese (ç), Greek, Russian. The accents sit on a page of their own, and the Greek and Russian keyboards have the Latin letters behind "abc", for addresses and passwords.
- "Keyboard" in Settings (in the car after "Units", on the phone in Car screen) picks another layout. Chinese types Latin letters.

## Units
- Units has a new choice for the United Kingdom: miles and yards, with temperatures in °C. With Auto, phones set to the UK get it by themselves. Thanks to aliicex for the idea and the first version (PR #54).

## Connection
- Head units that reset or hung up the moment myCar asked for their services (issue #53: a Dynavin N7 Pro, by cable and through a wireless adapter) should now connect. The owner of that Dynavin reports that with 0.8.3-alpha2 it connects through the wireless adapter, with the phone's VPN off; by cable it isn't tried yet. myCar's request with the phone's icons went out in two frames; it now fits in one, as Android Auto's does.
- A head unit that doesn't answer one request (with the icons or without) gets the other one the next time: after ten seconds of silence, or after two hang-ups in a row.
- A head unit that starts over on a connection that stayed up (behind a wireless adapter) gets a new TLS session instead of waiting for good.
- Cars that answer today get the same request as before.

## Updates
- Two channels in Settings > General > Updates: "Stable", as before, and "Experimental". Experimental also brings the test builds, which come out before a normal release for whoever wants to try it first, and then the normal release, by itself. Expect bugs in a test build.
- A test build installs over myCar like any update, and the normal release installs over the test build. A phone running a test build is on the Experimental channel until the normal release is in, unless you choose Stable.

## Logs
- "Save as file" next to "Share" in Live logs, and "Save" on each earlier log (issue #58): Android's file picker chooses where, for a phone with no app to share a file with.
- Web players (Spotify and the others): when Play brings no music, the log now says what the page's player reported (issue #49), with no titles, searches or addresses.

## Also
- CARS.md: Ferrari Amalfi (issue #51), Škoda Superb III (issue #57) and Volkswagen T-Roc 2017 (from the GrapheneOS forum).

## Checked
- Built and unit-tested in CI. The connection changes ran against a made-up head unit that starts over, hangs up and stays silent, on the real session code.
- In CI's emulator, on Android 14 and Android 17, on the release's own branch: Android's question with one tap; the yes kept, with its notification; the next drive capturing with no question on a phone locked by a PIN; the yes ending after its time, and going at once when every car is on Bluetooth; the notification after a restart, and none when Android only starts myCar again (from Android 15 it sends "boot completed" to an app that was stopped and reopened).
- With the adb permission: the answer taken over the lock screen with the accessibility service on; without it, the question waiting for the unlock, as before.
- The keyboards (letters, accents, Latin letters, symbols) at 800x480 and 1920x720, Cinema's search, and the new rows of the car's Settings (Units, Keyboard, Remember my choice) at both sizes and in Russian.
- Spotify's web player, the map by day, the app grid, the car's Settings and the phone's screens in German.
- The update channels: the Updates window with Stable and Experimental, "Check now" on both against GitHub, a test build installed over a normal one with the same version code and the normal one over it (the flag each time, What's new on the car screen once).
- myCar 0.8.3 came out first as an experimental release, 0.8.3-alpha2, built from the same code: that one has been tried in a car, and the owner of the Dynavin of issue #53 reports that it connects with it through the wireless adapter.
- Not tried: with real sound (the emulator plays none); what Android 15 hides of notifications while the yes is kept (CI's build holds the permission that keeps them visible); on GrapheneOS; with the Dynavin by cable; a Spotify account (for the Play diagnosis); an update that myCar downloads by itself from a test build to the normal release (CI installs the builds from a computer).
