# Sourced by .github/car-preview.sh: the phone's Home with its map (ui/HomeScreen.kt, HomeMap.kt,
# HomeSearch.kt, HomeConsole.kt) and the place chosen there on its way to the car's map app
# (car/PlaceForCar.kt). Only when named in the workflow's "shots" ("home" takes them all). The
# debug build sets the Home up from the intent that opens it (ui/HomePreview.kt).
#
# The map's tiles and the search are the real ones: OpenFreeMap and Photon's public server, from
# the runner. The places are public ones in and around Milan, where the emulator says it is.
#
#  home-map           the Home in myCar's dark theme: as it opens, the bar opened (where the words
#                     go), words typed, what Photon found, the place picked with its card and pin,
#                     "Take me here", the place waiting in the bar, myCar closed and opened again
#                     (the place still waits, the map opens on it), the X. At the end the log is
#                     searched for the words and the place: neither may be there.
#  home-map-big       the same Home on a full-size phone (1080x2400 at 420 dpi, as Release check
#                     sets the emulator): dark and light, a place waiting, a place picked, connected.
#  home-map-light     myCar's light theme, with a place waiting.
#  home-map-states    the console while connecting, connected and after a start that failed.
#  home-map-off       the map turned off in Settings: the same Home on plain ground, and a search.
#  home-map-offline   no network: the Home, and a search that says so.
#  home-map-cards     the cards of the moment over the map (here: the setup left half way).
#  home-map-it        in Italian, as the approved picture is, and in pirate speak.
#  home-map-settings  Settings > General: the Home's two settings and the search service's dialog.
#  home-map-fell      the map left off after myCar fell twice as it started (pretended), tried again
#                     from the Home's note; three runs stopped with the map starting leave it on.
#  place-to-car       a place chosen on the phone, then the car's screen comes up: Vela Maps opens on
#                     its route to it (ACTION_NAVIGATE with the coordinates and the name), which waits
#                     for the tap on "Go" and starts at it. And small.
#  place-to-car-live  the same with the map already on the car's screen when the place is picked.
case " ${ONLY:-} " in *" home "*) ONLY="$ONLY home-map home-map-big home-map-light home-map-states home-map-off home-map-offline home-map-cards home-map-it home-map-settings home-map-fell place-to-car place-to-car-800x480 place-to-car-live" ;; esac

# What the app weighs with the map's library in it (the debug build carries two processors' worth).
if [ -n "${ONLY:-}" ] && [ -f build/myCar-debug.apk ]; then
    case " $ONLY " in *" home-map "*)
        echo "--- the debug APK ---"
        ls -l build/myCar-debug.apk
        unzip -lv build/myCar-debug.apk | grep -E "libmaplibre|lib/.*\.so" | awk '{print $1, $3, $NF}' ;;
    esac
fi

HOME_ACT="$PKG/io.github.sirionero.mycar.MyCarActivity"
DUOMO="45.4641,9.1919,Duomo di Milano"
MONZA="45.6190,9.2816,Autodromo Nazionale Monza"

home_named() { case " ${ONLY:-} " in *" $1 "*) return 0 ;; *) return 1 ;; esac; }
# home_open <extras>: myCar's Home from a stopped app, set up by the extras.
home_open() {
    adb shell am force-stop "$PKG"
    adb shell "am start -n $HOME_ACT --es screen home $1" >/dev/null
}
home_shot() { adb exec-out screencap -p > "$1"; }
# The first of what was found: just under the bar's field.
home_first_found() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    local b dpi
    b=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -m1 -F 'class="android.widget.EditText"' |
        sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p')
    [ -z "$b" ] && { echo "home: no search field on screen"; return 1; }
    dpi=$(adb shell wm density | tr -d '\r' | sed -n 's/.*: \([0-9]*\)$/\1/p' | tail -1)
    set -- $b
    adb shell input tap $(( ($1 + $3) / 2 )) $(( $4 + 56 * ${dpi:-160} / 160 ))
}
# home_logs <folder> <words that may not be in the log...>: myCar's log, what the map's library
# said, any crash; then the check that the log names neither the words searched nor the place.
home_logs() {
    local d=$1 found
    shift
    adb logcat -d -s myCar > "$d/log.txt"
    adb logcat -d | grep -iE "Mbgl|MapLibre" | tail -80 > "$d/map-log.txt"
    adb logcat -d -b crash > "$d/crash.txt" 2>&1
    grep -h "FATAL\|AndroidRuntime" "$d/crash.txt" | head -5 || true
    grep -q "FATAL" "$d/crash.txt" || echo "$(basename "$d"): no crash"
    # What myCar wrote, without the time each line starts with (a time can look like a coordinate).
    sed -E 's/^.*myCar *: //' "$d/log.txt" > "$d/said.txt"
    grep -h "found in\|place\|map\|answer" "$d/said.txt" | cut -c1-170 | tail -12
    for word in "$@"; do
        found=$(grep -ci -- "$word" "$d/said.txt")
        [ "$found" = 0 ] || echo "$(basename "$d"): PRIVACY: \"$word\" is in myCar's log $found times"
    done
    echo "$(basename "$d"): the log searched for: $*"
}

home_map() {
    home_named home-map || return
    local d=previews/home-map i
    mkdir -p $d
    adb logcat -c
    home_open "--es phoneTheme dark --es waitingPlace none --ez homeCards false"
    sleep 16; home_shot $d/01-home.png
    tap_text "Where to?"; sleep 3; home_shot $d/02-search.png
    adb shell input text "duomo%smilano"; sleep 2; home_shot $d/03-typed.png
    tap_match 'content-desc="Search"'
    for i in $(seq 1 15); do has_like "Found by Photon" && break; has_like "Try again" && break; sleep 1; done
    sleep 1; home_shot $d/04-found.png
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    echo "--- what Photon found (the names on screen) ---"
    adb shell cat /sdcard/ui.xml | tr '>' '\n' | sed -nE 's/.*text="([^"]+)".*/\1/p' | head -14
    home_first_found; sleep 6; home_shot $d/05-place.png
    tap_text "Take me here"; sleep 3; home_shot $d/06-waiting.png
    # myCar closed and opened again: the place still waits, and the map opens on it.
    home_open "--ez homeCards false"
    sleep 12; home_shot $d/07-again.png
    tap_match 'content-desc="Take the place away"'; sleep 2; home_shot $d/08-removed.png
    home_logs $d duomo milano "45\.46" "9\.19"
}
home_map

# On a full-size phone: the emulator's screen made 1080x2400 at 420 dpi for the shots, and put back.
home_map_big() {
    home_named home-map-big || return
    local d=previews/home-map-big i
    mkdir -p $d
    adb logcat -c
    adb shell wm size 1080x2400; adb shell wm density 420; sleep 3
    home_open "--es phoneTheme dark --es waitingPlace none --ez homeCards false"
    sleep 18; home_shot $d/01-home.png
    # The keyboard up: the console gives way, the map's credits stand above the keys.
    tap_text "Where to?"; sleep 3; home_shot $d/01b-search.png
    adb shell input text "duomo%smilano"; sleep 2; home_shot $d/01c-typed.png
    tap_match 'content-desc="Search"'
    for i in $(seq 1 15); do has_like "Found by Photon" && break; has_like "Try again" && break; sleep 1; done
    sleep 1; home_shot $d/02-found.png
    home_first_found; sleep 7; home_shot $d/03-place.png
    tap_text "Take me here"; sleep 3; home_shot $d/04-waiting.png
    home_open "--es phoneTheme dark --ez homeCards false --es homeState connected"
    sleep 12; home_shot $d/05-connected.png
    home_open "--es phoneTheme light --ez homeCards false"
    sleep 14; home_shot $d/06-light.png
    home_open "--es phoneTheme dark --es waitingPlace none"
    sleep 10; home_shot $d/07-cards.png
    home_logs $d duomo milano
    adb shell wm size reset; adb shell wm density reset; sleep 3
}
home_map_big

home_map_light() {
    home_named home-map-light || return
    local d=previews/home-map-light
    mkdir -p $d
    adb logcat -c
    home_open "--es phoneTheme light --es waitingPlace '$DUOMO' --ez homeCards false"
    sleep 16; home_shot $d/01-waiting.png
    tap_text "Duomo di Milano"; sleep 3; home_shot $d/02-search.png
    adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 2
    home_open "--es phoneTheme light --es waitingPlace none --ez homeCards false"
    sleep 12; home_shot $d/03-home.png
    home_logs $d duomo
    home_open "--es phoneTheme dark --es waitingPlace none"; sleep 2
}
home_map_light

home_map_states() {
    home_named home-map-states || return
    local d=previews/home-map-states s
    mkdir -p $d
    adb logcat -c
    for s in connecting connected failed; do
        home_open "--es phoneTheme dark --es waitingPlace none --ez homeCards false --es homeState $s"
        sleep 12; home_shot $d/$s.png
    done
    # The arc of "connecting" goes round: a second look a moment later.
    home_open "--es phoneTheme dark --ez homeCards false --es homeState connecting"
    sleep 9; home_shot $d/connecting-2.png
    home_open "--es phoneTheme light --ez homeCards false --es homeState connected"
    sleep 12; home_shot $d/connected-light.png
    home_logs $d
    home_open "--es phoneTheme dark"; sleep 2
}
home_map_states

# The map left off after myCar fell twice as it started (pretended: nothing falls here), then tried again.
home_map_fell() {
    home_named home-map-fell || return
    local d=previews/home-map-fell
    mkdir -p $d
    adb logcat -c
    home_open "--es phoneTheme dark --ez homeMap true --ei homeMapFalls 2 --es waitingPlace none --ez homeCards false"
    sleep 10; home_shot $d/01-left-off.png
    tap_text "Try again"; sleep 12; home_shot $d/02-tried-again.png
    # A run stopped on request with the map starting is no fall: the map is there at the next opening.
    adb shell am force-stop "$PKG"
    adb shell "am start -n $HOME_ACT --es screen home" >/dev/null; sleep 1
    adb shell am force-stop "$PKG"
    adb shell "am start -n $HOME_ACT --es screen home" >/dev/null; sleep 1
    adb shell am force-stop "$PKG"
    adb shell "am start -n $HOME_ACT --es screen home" >/dev/null
    sleep 12; home_shot $d/03-after-three-stops.png
    home_logs $d
}
home_map_fell

home_map_off() {
    home_named home-map-off || return
    local d=previews/home-map-off i
    mkdir -p $d
    adb logcat -c
    home_open "--es phoneTheme dark --ez homeMap false --es waitingPlace none --ez homeCards false"
    sleep 6; home_shot $d/01-home.png
    tap_text "Where to?"; sleep 3
    adb shell input text "castello%ssforzesco"; sleep 2
    tap_match 'content-desc="Search"'
    for i in $(seq 1 15); do has_like "Found by Photon" && break; has_like "Try again" && break; sleep 1; done
    sleep 1; home_shot $d/02-found.png
    home_first_found; sleep 3; home_shot $d/03-place.png
    tap_text "Take me here"; sleep 3; home_shot $d/04-waiting.png
    home_logs $d castello sforzesco
    # No address of a tile may have been asked for with the map off.
    echo "home-map-off: lines of the map's library in Android's log: $(wc -l < $d/map-log.txt)"
    home_open "--ez homeMap true --es waitingPlace none"; sleep 2
}
home_map_off

home_map_offline() {
    home_named home-map-offline || return
    local d=previews/home-map-offline
    mkdir -p $d
    adb logcat -c
    adb shell cmd connectivity airplane-mode enable; sleep 4
    home_open "--es phoneTheme dark --es waitingPlace '$DUOMO' --ez homeCards false"
    sleep 12; home_shot $d/01-home.png
    tap_text "Duomo di Milano"; sleep 3
    adb shell input text "duomo%smilano"; sleep 2
    tap_match 'content-desc="Search"'; sleep 4; home_shot $d/02-search.png
    adb shell cmd connectivity airplane-mode disable; sleep 8
    tap_text "Try again"; sleep 8; home_shot $d/03-again.png
    home_logs $d duomo
    home_open "--es waitingPlace none"; sleep 2
}
home_map_offline

home_map_cards() {
    home_named home-map-cards || return
    local d=previews/home-map-cards
    mkdir -p $d
    adb logcat -c
    home_open "--es phoneTheme dark --es waitingPlace none"
    sleep 14; home_shot $d/01-cards.png
    adb shell input swipe $((W / 2)) $((H * 45 / 100)) $((W / 2)) $((H * 25 / 100)) 400; sleep 2; home_shot $d/02-scrolled.png
    home_open "--es phoneTheme dark --es waitingPlace '$DUOMO'"
    sleep 12; home_shot $d/03-with-a-place.png
    home_logs $d duomo
    home_open "--es waitingPlace none"; sleep 2
}
home_map_cards

home_map_it() {
    home_named home-map-it || return
    local d=previews/home-map-it i
    mkdir -p $d
    adb logcat -c
    adb shell cmd locale set-app-locales "$PKG" --locales it
    home_open "--es phoneTheme dark --es waitingPlace none --ez homeCards false"
    sleep 14; home_shot $d/01-home.png
    tap_text "Dove vuoi andare?"; sleep 3; home_shot $d/02-cerca.png
    adb shell input text "duomo%smilano"; sleep 2
    tap_match 'content-desc="Cerca"'
    for i in $(seq 1 15); do has_like "Trovati da Photon" && break; has_like "Riprova" && break; sleep 1; done
    sleep 1; home_shot $d/03-trovati.png
    home_first_found; sleep 6; home_shot $d/04-posto.png
    tap_text "Portami qui"; sleep 3; home_shot $d/05-aspetta.png
    home_open "--es phoneTheme dark --ez homeCards false --es homeState connected"
    sleep 10; home_shot $d/06-collegato.png
    adb shell cmd locale set-app-locales "$PKG" --locales it-XP
    home_open "--es phoneTheme dark --ez homeCards false"
    sleep 10; home_shot $d/07-pirata.png
    adb shell cmd locale set-app-locales "$PKG" --locales de
    home_open "--es phoneTheme dark --ez homeCards false"
    sleep 10; home_shot $d/08-de.png
    adb shell cmd locale set-app-locales "$PKG" --locales ru
    home_open "--es phoneTheme dark --ez homeCards false"
    sleep 10; home_shot $d/09-ru.png
    home_logs $d duomo
    adb shell cmd locale set-app-locales "$PKG" --locales en-US
    home_open "--es waitingPlace none"; sleep 2
}
home_map_it

home_map_settings() {
    home_named home-map-settings || return
    local d=previews/home-map-settings i
    mkdir -p $d
    adb logcat -c
    adb shell am force-stop "$PKG"
    adb shell am start -n "$HOME_ACT" --es screen settings --es phoneTheme dark >/dev/null
    sleep 4; tap_text "General"; sleep 3
    for i in 1 2 3 4 5 6 7 8; do
        has_text "Place search" && break
        adb shell input swipe $((W / 2)) $((H * 60 / 100)) $((W / 2)) $((H * 40 / 100)) 400; sleep 1
    done
    home_shot $d/01-general.png
    tap_text "Place search"; sleep 2; home_shot $d/02-service.png
    adb shell input text "ftp://nowhere"; sleep 1; tap_text "OK"; sleep 2; home_shot $d/03-refused.png
    tap_text "Cancel"; sleep 1
    tap_text "Map on the Home"; sleep 2; home_shot $d/04-map-off.png
    tap_text "Map on the Home"; sleep 1
    adb shell input keyevent 4; sleep 1
    tap_text "About"; sleep 3
    for i in 1 2 3 4 5 6 7 8 9 10; do
        has_text "Map credits" && break
        adb shell input swipe $((W / 2)) $((H * 60 / 100)) $((W / 2)) $((H * 40 / 100)) 400; sleep 1
    done
    home_shot $d/05-credits.png
    home_logs $d
}
home_map_settings

# place_told <shot> <where "Go" is>: what the log says of a place handed to the car's map, whether it
# names the place (it must not), and whether the route waited for the driver's tap on "Go".
place_told() {
    local log="previews/$1/log.txt" offered started
    [ -s "$log" ] || log="previews/$1/stream.txt"
    grep -h "places\|host: \|route\|VelaCar" "$log" 2>/dev/null | sed -E 's/^.*myCar *: //' | cut -c1-200 | head -24
    echo "$1: lines of myCar's log that name the place: $(grep "myCar *: " "$log" 2>/dev/null | sed -E 's/^.*myCar *: //' | grep -ci "monza\|autodromo\|45\.61\|9\.28")"
    # From the route's start screen to the route starting, by the log's clock: the tap on "Go" comes
    # at least 20 s after it, and the host's own countdown, were it running, would start the route in 5.
    offered=$(grep -m1 "host: template = RoutePreviewNavigationTemplate" "$log" 2>/dev/null | awk '{ split($2, t, ":"); print int(t[1] * 3600 + t[2] * 60 + t[3]) }')
    started=$(grep -m1 "host: navigation started" "$log" 2>/dev/null | awk '{ split($2, t, ":"); print int(t[1] * 3600 + t[2] * 60 + t[3]) }')
    if [ -z "$offered" ]; then
        echo "$1: the map app never showed its route to the place"
    elif [ -z "$started" ]; then
        echo "$1: the route never started: the tap on Go at $2 did nothing"
    elif [ $((started - offered)) -ge 18 ]; then
        echo "$1: the route waited $((started - offered)) s on its start screen for the driver's tap on Go, and started at it"
    else
        echo "$1: THE ROUTE STARTED BY ITSELF, $((started - offered)) s after its start screen showed"
    fi
}

# place_to_car <name> <width> <height> <dpi> <where the map app's "Go" is on that screen>
place_to_car() {
    home_named "$1" || return
    installed $VELA || { echo "$1: no Vela Maps on the emulator"; return; }
    # Chosen on the phone first, as the Home keeps it; a moment for it to be written down.
    home_open "--es phoneTheme dark --es waitingPlace '$MONZA' --ez homeCards false"
    sleep 12; mkdir -p "previews/$1-phone"; home_shot "previews/$1-phone/01-before.png"
    # Ten shots with nobody touching the car's screen (25 s: the route must not start by itself),
    # then the tap on "Go" and one more.
    LOGTAGS="VelaCar" shoot "$1" "$2" "$3" "$4" "$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$5;$WAIT"
    echo "--- $1: the place chosen on the phone, as the car's map starts ---"
    place_told "$1" "$5"
    # Back on the phone: the place no longer waits.
    home_open "--es phoneTheme dark --ez homeCards false"
    sleep 10; home_shot "previews/$1-phone/02-after.png"
}
place_to_car place-to-car 1920 720 240 "525,522"
place_to_car place-to-car-800x480 800 480 160 "250,348"

# The place picked on the phone with the map already on the car's screen: the Home opens over the
# car's preview (which keeps drawing behind it) with the place, as "Take me here" leaves it.
place_live_pick() {
    adb shell "am start -n $HOME_ACT --es screen home --es phoneTheme dark --ez homeCards false --es waitingPlace '$MONZA'" >/dev/null
    sleep 7
    mkdir -p previews/place-to-car-live-phone
    home_shot previews/place-to-car-live-phone/01-picked.png
}
place_to_car_live() {
    home_named place-to-car-live || return
    installed $VELA || { echo "place-to-car-live: no Vela Maps on the emulator"; return; }
    # No place waits as the car's screen comes up: Vela opens on its own map.
    home_open "--es phoneTheme dark --es waitingPlace none --ez homeCards false"; sleep 8
    LOGTAGS="VelaCar" shoot place-to-car-live 1920 720 240 "$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;525,522;$WAIT" place_live_pick
    echo "--- place-to-car-live: the place chosen on the phone with the map already on the car's screen ---"
    place_told place-to-car-live "525,522"
}
place_to_car_live

# As the other shots expect the phone: its own theme, the map on, no place waiting.
if home_named home-map || home_named home-map-light || home_named home-map-states || home_named home-map-off || home_named place-to-car || home_named place-to-car-live; then
    home_open "--es phoneTheme phone --ez homeMap true --es waitingPlace none"; sleep 2
    adb shell am force-stop "$PKG"
fi
