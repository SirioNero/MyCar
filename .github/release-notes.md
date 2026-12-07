<p align="center"><img src="https://raw.githubusercontent.com/SirioNero/MyCar/main/docs/readme/roger-banner.svg" alt="myCar 0.8: the dock's bubbles fan out over a night sea, a pirate ship sails and a gold course leads to a star. You choose it all: your car is your course." width="100%"></p>

myCar 0.8.0-alpha: you choose it all, your car is your course. Each of your cars can keep settings of its own, the dock goes on any edge of the screen, and Roger turns it into bubbles you put anywhere. On the phone, a new welcome shows what's new since 0.7.

<p align="center"><img src="https://raw.githubusercontent.com/SirioNero/MyCar/main/docs/screenshots/roger.gif" alt="Roger's welcome on the car's screen: the dock's buttons rise out of their bar, fan out and land in their places, and the motto comes up" width="100%"></p>

## My cars
- myCar now remembers every car it connects to: on the phone, Settings > My cars lists them, with when you last drove each.
- Any of them can keep settings of its own (on its page there, or in the car at the top of Settings). When you turn them on, the car takes a copy of the settings as they are now. From then on, a change for every car never reaches it: a car with settings of its own changes only from its own page, or in the car while it's connected.
- What a car keeps: the size and look of the car's screen, the wallpaper, the pages beside the map and what's beside it, the apps pinned, ordered and hidden, the Jolly key, the small player, the dock and its bubbles, Autoplay, spoken directions, and the audio (Bluetooth in one car, Automatic in another, with "Keep the car's radio" for each). The voice assistant, the language and your accounts stay the same in every car.
- A car's page also renames it, starts it again from every car's settings, or forgets it. "Change this car's screen" opens the Car screen settings for that car, with a band on top saying whose they are.
- Android's question for screen sharing and for sound through myCar can't be remembered for a car: Android asks again at each connection. The one-off adb command in Help, Bluetooth, or music played by myCar itself (Xonos, the music services) still spare you the question.

## The dock where you want it
- Settings > Dock position, in the car or on the phone in Car screen: down the left (as always) or the right, or across the top or the foot of the car's screen. Across, the dock is one row with the same things from left to right.
- The screen moves aside without starting again: the map keeps drawing while the dock moves.

## Roger
- The fifth choice, Roger, has no bar at all: every button of the dock (the clock, the next turn, the map, the song, your apps, the Jolly key, the microphone and the app grid) becomes a bubble over the screen, the app's own icon filling it.
- Hold a bubble and drag it anywhere, over the map too: it stays there for the next drives, and one let go over another moves beside it. Held and let go without moving, it does what holding it does in the dock (an app's menu, the full player, the Jolly key's choice). "Put the bubbles back" brings them back down the left.
- The map's cards and buttons, and the pages beside the map, keep clear of the bubbles along an edge; the map itself goes on under them.
- Away from the dashboards (the app grid, the settings, an app) the bubbles fly together into one big bubble across the foot, clear of what's on screen, and fly back to where you put them on the way home.
- Picking Roger plays a short welcome the next time the dashboards show: the bubbles leave their bar, fan out across the screen and land in their places, while the motto comes up.

## A new welcome on the phone
- After updating, the phone shows what's new since 0.7, a page each: your cars, the dock and Roger, the Jolly key with its colours, Games, the call's bubble, Cinema for other apps (NewPipe, a shared link) and the app's new looks. 127 bugs were fixed between 0.7.0 and 0.8.0.
- Settings > Support myCar is now Buy me a coffee (Pour Binks a sake in pirate speak): any amount of Bitcoin, with buttons to open your wallet or copy the address.

## Since 0.7, in short
- 0.7.1-0.7.2: the map's location with the phone locked in a pocket, Autoplay that waits for the car's Bluetooth instead of playing from the phone's speaker.
- 0.7.3: Xonos's engine from its 0.1.55, with every song showing its cover in the car.
- 0.7.4: the call's bubble over every screen, the Jolly key, video covers for Spotify Web, raised panels, the car's radio kept until the phone plays, quicker wireless starts, upright car screens.
- 0.7.5-0.7.7: a VPN that keeps myCar off the car's Wi-Fi said at once, apps that refuse myCar as a host said clearly, turns on the instrument cluster, Cinema for other apps, the app grid as a list, the phone's location for web pages, head units that go quiet.
- 0.7.8-0.7.9: Games (Game Boy, Game Boy Color and Game Boy Advance, with mGBA), on the pages beside the map too, with the phone as the controller; the Jolly key's colour and icon; myCar's icon on the phone.

## Fixed before the release
- A bubble held while the screen changed (to the app grid, or Roger's welcome starting) no longer opened its menu or the player as if let go: it goes back to its place.
- Music apps that let only Google's apps browse their library (Roon ARC, Audiobookshelf) are still played from their session, and their Browse tab now offers what works from there: a search the app plays from, when it takes one, and its queue.

## Checked
- Built and unit-tested in CI (the rules of the car profiles and of the bubbles: where they start, where one let go goes, the room the dashboards leave them, the big bubble). The car preview in CI shows the dock on each edge at 1920x720 and 800x480 with the settings staying where they were, the bubbles on Home, dragged, let go over another and held, the big bubble on the app grid, the player and the settings and the bubbles back on Home, Roger's welcome (slowed down), My cars on the phone, and the new welcome's pages in several languages.
- Not tried with a real car.
