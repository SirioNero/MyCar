myCar 0.7.9-alpha: games without opening Games. A game can sit on a page beside the map or right beside the map, music that's playing keeps playing, and "Control on phone" turns the phone into the game's controller with one tap.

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

## Connection
- A car whose wireless adapter ends the drive but keeps its Bluetooth channel open (a Honda CR-V's did so when the reversing camera showed, #40) no longer stays disconnected until Connect: with "Connect wirelessly by itself" on, myCar closes that silent channel after 20 s and listens for the car again by itself, as Connect would.

## Checked
- Built and unit-tested in CI (the layout of the keys in a part of a page, and the rule for the Bluetooth channel after a drive). The car preview in CI shows a game in half a page at 1920x720 and 800x480, Games beside the map with music playing on (the game quiet, the music in the small player), and "Control on phone" from the car with the controller on the phone and the picture alone on the car.
- Not tried with a real car. The fix for #40 isn't tried with the Honda CR-V.
