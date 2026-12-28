myCar 0.8.5: notifications you can read while myCar keeps Android's yes, Roger in the status bar, and myGlass, the Home screen by the same author, can search the music and video services that are on in myCar.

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

## Search from myGlass
- myGlass is a Home screen (a launcher) by myCar's author. Its search can now find songs and videos in the services that are on in myCar's Music settings (Spotify, YouTube Music, SoundCloud) and on YouTube from Cinema. It needs myGlass 0.9.0 or newer; without myGlass on the phone nothing changes, and nothing new shows.
- Nothing is searched until you say yes on the card myGlass shows when it finds myCar. "Search from myGlass" in Settings > Music, there only with myGlass installed, turns it off, and says what it does also while it is off.
- The sign-ins never leave myCar: myGlass gets only answers (title, artist, length, cover, the song's web address), never a cookie, a token or a password. myCar answers myGlass alone, checked by its name and its signature at every call.
- **How it reads, said plainly**: myCar opens each service's own web search page, out of sight, with the sign-in made in myCar, and reads the results as the page shows them. The services' rules don't allow an app to read their pages, Spotify's among them: its Developer Policy says so, and its User Guidelines forbid "crawling or scraping" it "by automated means". Whether to turn it on is your choice; off, myCar opens none of those pages for it.
- What is searched is not written to myCar's log, and requests of the page that would carry the words to other sites (visit counters) are stopped; in the checks the words were in none of myCar's files afterwards. Not covered: what the service itself keeps about a search made with your account, as with any search there.
- Nothing is searched while myCar is on a car's screen, and a search under way stops when a car connects: the car's own pages are never touched.
- A service may answer a search by asking whether a person is there, as Spotify's page did once in the checks: that search then gives nothing, and the next one may.
- The other services (Apple Music, Amazon Music, Deezer, TIDAL, Qobuz, the other Cinema sites) give no results: myGlass gets only the address of their results page.

## Maps, from 0.8.4
0.8.4 came out only as an experimental release: who comes from 0.8.3 gets this with 0.8.5.
- myCar has no map of its own: the map on the car's screen is drawn by a map app on the phone. A phone with none that works with myCar had an empty map page in the car, and nothing saying why.
- The setup list has a new step, "Maps", and Home a card: "Get Vela Maps". One tap and myCar downloads Vela Maps (free and open source, with OpenStreetMap maps, made by another developer) from the latest release on Vela's own GitHub page, checks that it is the genuine one, signed with the key Vela publishes, and hands it to Android's installer, which asks before it installs anything.
- The first time, Android also asks to let myCar install apps: turn that on, and its question to install comes right after. myCar says so while the file downloads.
- After the install, open Vela Maps once on the phone: it asks for the location there, and the map in the car needs it. The setup list's big button opens it, and Home reminds you once.
- Nothing is asked of GitHub before the tap, and nothing of Vela is inside myCar. A file that isn't Vela's own is deleted and never installed.
- "Not now" puts the step and the card away. Organic Maps, OsmAnd and the other map apps for the car count too: with one on the phone the step is done by itself. Google Maps and Waze don't count: they work only with Google's Android Auto.

## Maps on the car's screen, from 0.8.4
- With no map app to start, the map page now says what to do, in a panel over the wallpaper and in a line read at a glance: when you're parked, open myCar on your phone and tap "Get Vela Maps".
- "Show on the phone", there only while the car stands still, brings myCar to the front of the phone with the card. For a moment the page says where to look: with the phone locked, unlock it and open myCar.
- Once a map app is on the phone the map starts by itself, also in the middle of a drive: no need to connect the car again.

## Checked
In progress: this version joins two branches, and the checks on the joined code are being run. Until now, on each branch before the two were joined:
- Built and unit-tested in CI.
- In CI's emulator, with myCar not holding the permission that keeps notifications visible, and a test app that plays a tone and posts a message:
  - Android 17: with "During the drive", the entire screen with one tap, and the message's text hidden while the yes is kept. With "Until the phone restarts", myCar's note, then one app in 3 taps: the tone's sound captured, the message's text shown (also after closing the app that was shared), and the next drive, with the phone locked by a PIN, starting with no question.
  - Android 16: with one app shared, the same (sound captured, text shown, the next drive with no question).
  - Android 15: the entire screen in both cases, one tap. With one app forced, the capture's service started without the microphone, and myCar kept running.
  - Roger on Android 17, at a phone's size: the chip next to the clock during a drive, also next to the red sign with the car's sound through myCar; with the yes kept and no drive, only the red sign. On Android 17 the small icons of myCar's silent notifications don't show in the status bar. On Android 16's emulator the chip's feature is off: no chip.
- Not tried: on a real phone, on GrapheneOS, in a car; with real sound (the emulator plays none); the chip on a real Android 16 phone; the assistant with the phone locked after the capture's service started without the microphone.
- Built and unit-tested in CI: who may call, what a page's row must have to be passed on, the two tables of services saying the same.
- Search from myGlass, in an emulator with Android 17 and with Android 15, with an app standing in for myGlass (signed with a key made for the test, which only the test's copy of myCar trusts): the yes and the switch; real searches on the real pages of Spotify, YouTube Music, SoundCloud and YouTube, signed out; an app with another name, and one with myGlass's name and another key, get nothing; the words searched found in none of myCar's files afterwards; a car arriving in the middle of a search ends it. On Android 15 one of the searches on Spotify was answered with its question whether a person is there, and found nothing; run again, all of it passed.
- The update, in an emulator with Android 17: this version, signed with myCar's key, installed over the published 0.8.4-alpha; Android takes it, the settings stay file by file, the flag of an update shows at the first opening and not at the second, and myCar still reaches its Home Assistant and Music Assistant. With debug builds, What's new on the car's screen shows these notes once.
- Not tried for Search from myGlass: with a real sign-in to any service (results may differ, and a service may ask a signed-in account things it doesn't ask here); on a real phone; with the real myGlass 0.9.0; on GrapheneOS.

## Checked for Maps, in 0.8.4
- Built and unit-tested in CI: which file is right for the phone, whose signature counts, the new step of the setup list.
- In an emulator with Android 14 and with Android 17, from a phone with no map app: the tap downloads Vela Maps from its real release on GitHub, checks it, and Android installs it, the first time through "Allow from this source"; the step is ticked, the big button opens Vela Maps, Home reminds to open it, and myCar keeps running through it all. With no network it says so, with another try; with the network gone half way through the download it says the download stopped; Cancel stops the download; "Not now" puts the card away and the setup list keeps the step.
- On the car's screen at 1920x720 and 800x480, alone and beside the music, at Large and Extra large: the page with no map, no button while the car moves, "Show on the phone" bringing Home's card into sight, and the map starting by itself right after Vela Maps is installed. The page's words were measured in the nine languages with the app's own font where the page is smallest, and the longest (French, Russian, Greek) looked at on the screen.
- Not tried: on a real phone, in a car, on GrapheneOS.
