myCar 0.7.8-alpha: Games. Game Boy, Game Boy Color and Game Boy Advance games on the car's screen or on the phone, a library of free games to download with one tap, your own files, and the phone as the controller.

## Games
- A new app in the car's app grid and on the phone in Settings > Games. The games run inside myCar with the [mGBA](https://mgba.io) emulator (MPL-2.0), built from source into the app: Game Boy, Game Boy Color and Game Boy Advance.
- In the car: keys on the screen beside the picture (or over it, where there's no room), the car's own keys, and the rotary knob (OK is A). On the phone: keys on the screen, upright or sideways, with a short buzz for each key, or a gamepad.
- Each game picks up where you left it: myCar keeps its saves and the point where you stopped, when you pause, every minute, and when you close it. "Start over" on the phone clears them.
- Games take the car's speakers like Cinema does, and pause for a call or when the car takes its speakers back. They never start again by themselves: a tap does.
- Games also opens by voice, in every language of myCar.

## A library of free games
- "Free games" lists 88 games (72 for Game Boy and Game Boy Color, 16 for Game Boy Advance) from [Homebrew Hub](https://hh.gbdev.io) by gbdev: games their authors share under a free licence, or let Homebrew Hub share. A tap downloads one and starts it. Each download is checked against the size and SHA-256 written in myCar's list, from a fixed commit.
- No game is inside the app, and myCar downloads nothing until you ask. There is no way to look for commercial games.
- "Add games from the phone" adds your own .gb, .gbc and .gba files, or a .zip with one inside (up to 32 MB).

## Playing on the car from the phone
- On the phone, "Play on the car's screen" opens the game on both screens, and the phone becomes the controller: a passenger can play while the picture is on the car's screen.

## Games only when parked
- On by default, as for Cinema: while the car moves, the game on the car's screen waits under a cover, and a passenger can keep playing on the phone. It can be turned off only on the phone, after a warning: playing while driving is dangerous and against the law in many countries.

## Checked
- Built and unit-tested in CI. mGBA's core is tested on Linux in CI with small test games that myCar makes itself (picture, sound, keys, saved state and the cartridge's memory), and the car preview in CI shows the library, the free games, a game downloaded and played on the car's screen at 1920x720 and 800x480, a Game Boy Advance game, the cover while the car moves, and the phone as the controller.
- Not tried with a real car, nor with a real gamepad.
- Nothing else changes from 0.7.7.

## Credits
- mGBA by Jeffrey Pfau and contributors (MPL-2.0), with blip_buf (LGPL-2.1) and inih (BSD-3-Clause); the free games' list from Homebrew Hub by gbdev, each game under its own licence. Their notices are in Settings > About > Games credits and in NOTICE.md.
