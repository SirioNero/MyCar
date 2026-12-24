myCar 0.8.4: a phone with no map app for the car gets one with a tap.

## Maps
- myCar has no map of its own: the map on the car's screen is drawn by a map app on the phone. A phone with none that works with myCar had an empty map page in the car, and nothing saying why.
- The setup list has a new step, "Maps", and Home a card: "Get Vela Maps". One tap and myCar downloads Vela Maps (free and open source, with OpenStreetMap maps, made by another developer) from the latest release on Vela's own GitHub page, checks that it is the genuine one, signed with the key Vela publishes, and hands it to Android's installer, which asks before it installs anything.
- The first time, Android also asks to let myCar install apps: turn that on, and its question to install comes right after. myCar says so while the file downloads.
- After the install, open Vela Maps once on the phone: it asks for the location there, and the map in the car needs it. The step and Home remind you once.
- Nothing is asked of GitHub before the tap, and nothing of Vela is inside myCar. A file that isn't Vela's own is deleted and never installed.
- "Not now" puts the step and the card away. Organic Maps, OsmAnd and the other map apps for the car count too: with one on the phone the step is done by itself. Google Maps and Waze don't count: they work only with Google's Android Auto.

## On the car's screen
- With no map app to start, the map page now says what to do, in a line read at a glance: when you're parked, open myCar on your phone and tap "Get Vela Maps".
- "Show on the phone", there only while the car stands still, brings myCar to the front of the phone with the card.
- Once a map app is on the phone the map starts by itself, also in the middle of a drive: no need to connect the car again.

## Checked
- Built and unit-tested in CI.
