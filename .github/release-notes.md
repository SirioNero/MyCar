myCar 0.7.9-alpha: games without opening Games. A game can sit on a page beside the map or right beside the map, music that's playing keeps playing, and "Control on phone" turns the phone into the game's controller with one tap. And the Jolly key and myCar's own icon get the colours you choose.

## Games on the pages beside the map
- "Games" is a new choice for a part of a page beside the map (in the car: the pencil by the page's dots, then a tap on a part; on the phone: Settings > Car screen > Pages beside the map). The game you played last plays right there, without opening Games; the arrow by its name picks another, or gets a free one.
- A bar over the game has its sound, "Control on phone", full screen and, where there's room, Pause. Where the part is big enough, the keys sit beside the picture, clear of the page's dots; in a small part the picture shows alone and the phone plays it.
- A game plays only on the page in view: turning the page pauses it, and it picks up where it was.

## Games beside the map (a choice, not the default)
- "Beside the map" can now be Games, so the map, the game and the music share the screen: the music goes on in the small player over the map. The music player stays the default.
- "Beside the map" can also be "Nothing, the map alone": the map by itself, with the music, when it plays, in the small player over the map.

## Music keeps playing
- A game no longer stops music that's playing (the car's music app, or any player on the phone): the game keeps quiet over it, says so for a moment, and its sound key turns its own sound on when you want it, over the music too.
- A call still pauses the game. It never starts again by itself: a tap does.

## Control on phone
- Next to every game in the car, full screen, on a page or beside the map, a "Control on phone" key opens the phone as the game's controller: its keys alone, big, with a short buzz, over the lock screen too. The car then shows the picture alone, bigger, with "Keys here too" to bring the car's keys back.
- On the phone, while a game is on the car's screen, Home has a card with "Control on phone", and the game full screen has it too. "Play here" turns the phone back into a whole screen of the game.

## The Jolly key's colour and icon
- The Jolly key in the car's dock takes one of 12 colours and one of 21 pictures (a bolt, a star, a house, a garage, a key, a call, a coffee, a skull...). Hold it in the car to choose, under what it does, or on the phone in Settings > Car screen > Colour and icon, with the key shown big as it will look.
- A tap on it now plays a short flourish: the key squashes and springs back, its picture turns and a ring and sparks in its colour burst around it. It lasts well under a second and doesn't hold up what the key does.

## myCar's icon on the phone
- Settings > General > App icon: Classic (the light blue padlock), Black and white, White, Monokai or Roger (the padlock with crossed bones). The themed icon of Android 13+ stays the same for all.
- The launcher can take a moment to show the new icon; if the old one stays on the home screen, remove it and add myCar again from the list of apps. While myCar is connected to the car the icon doesn't change, so the launcher never redraws in the middle of a drive.

## Connection
- A car whose wireless adapter ends the drive but keeps its Bluetooth channel open (a Honda CR-V's did so when the reversing camera showed, #40) no longer stays disconnected until Connect: with "Connect wirelessly by itself" on, myCar closes that silent channel after 20 s and listens for the car again by itself, as Connect would.

## Checked
- Built and unit-tested in CI (the layout of the keys in a part of a page, the rule for the Bluetooth channel after a drive, the Jolly key's saved look and the choice of the launcher icon). The car preview in CI shows a game in half a page at 1920x720 and 800x480, Games beside the map with music playing on (the game quiet, the music in the small player), and "Control on phone" from the car with the controller on the phone and the picture alone on the car; the Jolly key's chooser and its flourish (slowed down), the phone's window, and the app icon changed to Roger and back with myCar still open.
- Not tried with a real car. The fix for #40 isn't tried with the Honda CR-V.
