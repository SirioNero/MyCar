myCar 0.7.7-alpha: the phone's location for web pages, another way in for head units that go quiet, a clear message when Android keeps myCar off the network, apps like Audiobookshelf that stay playable, and voice models that fit more phones. From your reports and pull requests on GitHub.

## Location for web pages (issue #26)
- Web pages in the car can now ask for the phone's location, such as ABRP's website added to Cinema. The question shows on the car's screen: "Allow" lets that site have it from then on, "Not now" answers no for half an hour. On the phone, Settings > Cinema lists the sites you allowed, each with a button to take it back.
- Only for secure pages (https), as the web engine requires; nothing is asked if myCar has no location permission.

## Head units that go quiet (issue #37)
- Some head units accept the certificate and then never answer the request for the phone's services (a Kia Telluride 2021, an older Hyundai). Android Auto sends that request with the phone's icons and an id, and some units answer only to that. myCar now remembers a unit that stayed silent for 10 seconds and, from the next connection, asks it the way Android Auto does. With the cable, unplug it and plug it in again; wireless, myCar starts over by itself.
- Units that answer straight away don't change.

## When Android keeps myCar off the network (issue #34)
- With "Block connections without VPN" on (even with myCar excluded from the VPN), or with myCar's Network permission off on GrapheneOS, every wireless attempt was denied and myCar didn't say why. Now, after two attempts denied like that, myCar says so under "Connecting" and stops trying, instead of starting over.

## Apps that keep their library for Google (pull request #35, thanks to CptWaikiki)
- Audiobookshelf lets only Google's apps browse its library. myCar's attempt started its player and then the player closed, and myCar said the app kept closing. Now, when an app refuses, myCar keeps its player running while it controls it, so play, pause and skip keep working, also with the phone locked.

## Voice (pull request #30, thanks to pedrogarrett)
- The Canary model (and Parakeet small) need less free memory to load: on a Pixel 8 with 1.5 GB free myCar used to keep it out, where Gearslip loaded it. Bigger models keep their margins.
- A small model is ready 20 seconds after connecting, and the voice models stay for 2 minutes after a drive: a cable or Wi-Fi that drops for a moment no longer means loading them again. The large models (Parakeet large and multilingual, Whisper) still go as soon as the drive ends.

## Cars
- Pioneer SPH-DA360DAB (wireless adapter), Hyundai Santa Fe 2017 (wired), Mazda 6 2015 (MZD Connect firmware 74.00 with the newer USB hub, with the phone's Bluetooth address) and Renault Arkana 2024 (wireless adapter) join the list of cars that work, and the MG ZS hybrid 2024 works since 0.7.6. Thanks for the reports.

## Checked
- Built and unit-tested in CI, with new tests for the location rules, the service request with icons, and the denied network. The car preview in CI shows a page asking for the location, the card on the car's screen and the page receiving it.
- Not tried with a real car: not the Kia Telluride, not a VPN with "Block connections without VPN", not Audiobookshelf in this exact form (the pull request's author tried it on a Skoda Superb iV), not ABRP's website.
- Nothing changes for head units that answer straight away, without a VPN, and for apps that let myCar browse their library.
