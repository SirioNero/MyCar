myCar 0.8.1-alpha: Roger's bubbles float over everything and move nothing, the player's glass lets the video cover through, and the map can open without its suggestions.

## Roger
- On the map and its pages the bubbles now float over everything and move nothing: the map app's cards and buttons, the area the map app centres in, the player beside the map and the parts of the pages stay where they are, as without bubbles. In 0.8 the ones along an edge pushed all of these aside, and every app grew a bar of its own again, the very thing Roger was meant to remove.
- A bubble over a button? Hold it and drag it somewhere else; "Put the bubbles back" brings them back down the left.

## The player beside the map
- The glass under its controls is clearer (a lighter tint, a lighter blur), so the cover shows through it.
- With a video cover (Spotify Web), the video itself moves under the controls: the blurred still cover that stayed under the glass now fades away with the cover.

## Map suggestions at start
- New in Settings, in the car (under the mini player) or on the phone in Car screen: "Map suggestions at start". On, as always, the map app opens with what it shows first (Vela: its list of places).
- Off, myCar folds that first list over the map away behind a "Suggestions" button at the top left, and the map app gets the whole map to centre in. The button brings the list back. Once you open it, or the app moves on (a search, a route, a drive), the app's lists show as the app sends them for the rest of the drive.
- Each car can keep its own choice (My cars).

## Checked
- Built and unit-tested in CI (the rule that folds the suggestions: the map alone before them, a refreshed list, opened, another screen after them).
- The car preview in CI shows the bubbles on Home and on the pages with nothing moved aside, the player beside the map and its video cover under the glass, and the suggestions on, folded and opened again over a stand-in map (the emulator's Vela has no places to suggest and opens on the map alone).
- Not tried with a real car, nor with Vela's own suggestions.
