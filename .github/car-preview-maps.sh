# Sourced by .github/car-preview.sh: «Maps», a phone with no map app for the car (ui/MapsGet.kt,
# setup/MapInstall.kt, car/NoMap.kt). myCar has no map of its own: the setup list and Home offer to
# get Vela Maps with one tap, and the car's map page says where a map comes from. Only when named in
# the workflow's "shots" ("maps" takes them all): they take Vela off the emulator and put it back,
# and maps-get wipes myCar's data.
#
#  maps-none                the car's map page with no map app on the phone; 5 s in Vela arrives (as
#                           after myCar's own install) and the map starts by itself.
#  maps-none-800x480        the page on a small screen.
#  maps-none-split-800x480  the same with music beside it; maps-none-large-800x480 and
#                           maps-none-xl-800x480 with the car's screen at Large and Extra large too:
#                           the narrowest the page gets (no sign there, the words and the button).
#  maps-none-moving-800x480 while the car moves: the words stay, the button that sends to the phone goes.
#  maps-none-alone-large-800x480, maps-none-alone-xl-800x480
#                           the page to itself (the words in their own panel on the wallpaper) with
#                           the car's screen at Large and Extra large: the least room that panel has.
#  maps-none-fr-split-xl-800x480, maps-none-ru-split-xl-800x480, maps-none-el-xl-800x480
#                           the longest words where the page is shortest, at Extra large: French and
#                           pirate Russian beside the music, pirate Greek alone (measured with the app's
#                           font in the nine languages, plain and pirate: see ROOM_FOR_LARGE_WORDS).
#  maps-show                "Show on the phone" on that page: for a moment the page says where to look,
#                           and the phone's screen after it.
#  maps-get                 the phone, from a wiped myCar: the setup list with «Maps» as the next step,
#                           the tap, the real download from Vela's release on GitHub, the check of who
#                           signed it, Android's installer (the first time through its "allow from
#                           this source"), the step ticked with the reminder to open Vela Maps once,
#                           Home's reminder; then Vela taken away again for Home's card: no network
#                           (what went wrong), another try, Cancel, Not now.
case " ${ONLY:-} " in *" maps "*) ONLY="$ONLY maps-none maps-none-800x480 maps-none-split-800x480 maps-none-large-800x480 maps-none-xl-800x480 maps-none-moving-800x480 maps-none-alone-large-800x480 maps-none-alone-xl-800x480 maps-none-fr-split-xl-800x480 maps-none-ru-split-xl-800x480 maps-none-el-xl-800x480 maps-show maps-get" ;; esac

# Not car-preview.sh's installed(): the update-channel shot, when named too, puts another under that name.
has_vela() { adb shell pm list packages "$VELA" | tr -d '\r' | grep -qx "package:$VELA"; }
vela_back() { [ -f third-party/vela.apk ] && { has_vela || adb install -r -g third-party/vela.apk >/dev/null; }; }

maps_none() {
    case " ${ONLY:-} " in *" maps-none "*) ;; *) return ;; esac
    [ -f third-party/vela.apk ] || { echo "maps-none: no Vela to install during the shot"; return; }
    adb uninstall $VELA >/dev/null 2>&1
    shoot maps-none 1920 720 240 "$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT;$WAIT" \
        "adb install -r -g third-party/vela.apk >/dev/null && echo 'maps-none: Vela installed 5 s into the shot'"
    echo "--- the car with no map app, then one arrives ---"
    grep -h "an app arrived\|host: " previews/maps-none/log.txt previews/maps-none/stream.txt 2>/dev/null | cut -c1-200 | head -14
    vela_back
}
maps_none

maps_none_small() {   # maps_none_small <name> <extras>
    case " ${ONLY:-} " in *" $1 "*) ;; *) return ;; esac
    adb uninstall $VELA >/dev/null 2>&1
    EXTRA="$2" shoot "$1" 800 480 160 "$WAIT;$WAIT;$WAIT"
    vela_back
}
maps_none_small maps-none-800x480 ""
maps_none_small maps-none-split-800x480 "--ez demoSong true"
maps_none_small maps-none-large-800x480 "--ez demoSong true --es carScale 1.25"
maps_none_small maps-none-xl-800x480 "--ez demoSong true --es carScale 1.5"
maps_none_small maps-none-moving-800x480 "--ez moving true"
maps_none_small maps-none-alone-large-800x480 "--es carScale 1.25"
maps_none_small maps-none-alone-xl-800x480 "--es carScale 1.5"

maps_none_lang() {   # maps_none_lang <name> <language> <extras>
    case " ${ONLY:-} " in *" $1 "*) ;; *) return ;; esac
    adb uninstall $VELA >/dev/null 2>&1
    BEFORE="adb shell cmd locale set-app-locales $PKG --locales $2" EXTRA="$3" shoot "$1" 800 480 160 "$WAIT;$WAIT;$WAIT"
    adb shell cmd locale set-app-locales "$PKG" --locales en-US
    vela_back
}
maps_none_lang maps-none-fr-split-xl-800x480 fr "--ez demoSong true --es carScale 1.5"
maps_none_lang maps-none-ru-split-xl-800x480 ru-XP "--ez demoSong true --es carScale 1.5"
maps_none_lang maps-none-el-xl-800x480 el-XP "--es carScale 1.5"

# In front on the phone, as Android names it.
in_front() { focus | head -1 | sed -E 's/.*\{[^ ]+ [^ ]+ ([^ }]+).*/\1/'; }
# Android's installer, or the page it sends to, is over myCar. Not by its name: on Android 17 its
# windows are called by what they say ("Preparing", "Installing…") - the run on API 37.0 waited three
# minutes for a name that never came, and never pressed its "Done".
installer_up() {
    local i
    for i in $(seq 1 "$1"); do
        # Twice in a row: between two windows nothing has the focus for a moment.
        if ! in_front | grep -q "$PKG/"; then
            sleep 1
            in_front | grep -q "$PKG/" || return 0
        fi
        sleep 2
    done
    return 1
}

# Android's installer, whatever it asks next, until Vela is on the phone: its "not allowed to install
# from this source" (Settings, the switch), then "Install". A shot at each step. After the switch
# Android puts its question to install over that page by itself (PackageInstallerActivity's
# UnknownSourcesListener, there since Android 12): no Back, which would answer it with a no - the
# first run of this shot pressed it, found the switch again and turned it off.
through_installer() {   # through_installer <folder> <prefix>
    local i allowed=""
    for i in 1 2 3 4 5 6 7 8 9 10; do
        has_vela && return 0
        adb exec-out screencap -p > "$1/$2-$i.png"
        echo "maps-get: step $i, in front: $(in_front)"
        if tap_text "Install" || tap_text "INSTALL" || tap_text "Update" || tap_text "UPDATE"; then sleep 8; continue; fi
        if [ -z "$allowed" ] && has_text "Allow from this source"; then
            tap_text "Allow from this source"; allowed=1; sleep 4
            adb exec-out screencap -p > "$1/$2-$i-allowed.png"
            continue
        fi
        if tap_text "Settings" || tap_text "SETTINGS"; then sleep 4; continue; fi
        sleep 4
    done
    has_vela
}

maps_get() {
    case " ${ONLY:-} " in *" maps-get "*) ;; *) return ;; esac
    local d=previews/maps-get i pid
    mkdir -p $d
    adb uninstall $VELA >/dev/null 2>&1
    # The list of the release comes from api.github.com: whether the emulator reaches it (the first run didn't).
    echo "maps-get: api.github.com, from the emulator: $(adb shell 'ping -c 1 -W 3 api.github.com 2>&1 | head -1' | tr -d '\r'); from the runner: $(getent hosts api.github.com | head -1)"
    # Google's check of apps from elsewhere would put a question of its own before the install.
    adb shell settings put global package_verifier_enable 0
    adb shell settings put global verifier_verify_adb_installs 0
    adb shell pm clear "$PKG" >/dev/null
    adb logcat -G 4M >/dev/null 2>&1
    adb logcat -c
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity"
    sleep 6
    tap_text "Get certificates"; sleep 12
    if has_text "Open Android Auto"; then
        scroll_to "No Disable button?" && tap_text "No Disable button?"; sleep 1
        scroll_to "Keep Android Auto" && tap_text "Keep Android Auto"; sleep 2
    fi
    tap_text "Allow calls, map and music"
    for i in 1 2 3 4 5 6 7; do
        sleep 3
        tap_match "permission_allow_foreground_only_button" || tap_match "permission_allow_button" || break
    done
    # «Maps» is the next step now: its card framed and in sight, the big button gets Vela Maps.
    sleep 3; adb exec-out screencap -p > $d/01-maps-next.png
    has_text "Get Vela Maps" && echo "maps-get: the step offers Vela Maps" || echo "maps-get: NO offer of Vela Maps on the setup list"
    # Turning on "install apps" for myCar must not end its process: with a car connected that would end the drive.
    pid=$(adb shell pidof "$PKG" | tr -d '\r')
    tap_text "Get Vela Maps"
    sleep 1; adb exec-out screencap -p > $d/02-getting.png
    sleep 3; adb exec-out screencap -p > $d/03-downloading.png
    # Android's installer comes by itself once the file is here and checked.
    installer_up 90 || echo "maps-get: Android's installer never came up"
    sleep 2
    echo "maps-get: after the download, in front: $(in_front)"
    if through_installer $d 04-android; then
        echo "maps-get: Vela Maps installed through myCar"
    else
        echo "maps-get: Vela Maps NOT installed"
    fi
    echo "maps-get: myCar's process before the tap: $pid, after the switch and the install: $(adb shell pidof "$PKG" | tr -d '\r')"
    sleep 3; adb exec-out screencap -p > $d/05-installed.png
    # The installer's own "Done" (not the setup list's), then back from the page with the switch,
    # which the installer leaves in front: myCar again.
    if has_like "App installed"; then tap_text "Done" || tap_text "DONE" || adb shell input keyevent BACK; sleep 3; fi
    for i in 1 2; do
        in_front | grep -qi "settings" || break
        adb exec-out screencap -p > $d/05-settings-left-$i.png
        adb shell input keyevent BACK; sleep 3
    done
    sleep 2; adb exec-out screencap -p > $d/06-step-done.png
    echo "maps-get: back in $(in_front)"
    has_like "s map: Vela" && echo "maps-get: the step is ticked" || echo "maps-get: the step is NOT ticked"
    # Vela has never been opened: that is the one thing left, so the big button does it, with Done under it.
    if has_text "Open Vela Maps" && has_text "Done"; then
        echo "maps-get: the big button opens Vela Maps, with Done under it"
    else
        echo "maps-get: NO Open Vela Maps on the big button"
    fi
    adb logcat -d -s myCar > $d/log-install.txt
    # Done: Home, which says it once too, and brings that card into sight by itself (on this small
    # screen it sits under the fold).
    tap_text "Done"; sleep 4; adb exec-out screencap -p > $d/08-home.png
    has_text "Open Vela Maps" && echo "maps-get: Home reminds to open Vela Maps, in sight by itself" || echo "maps-get: the reminder is NOT in sight on Home"
    scroll_to "Open Vela Maps"; adb exec-out screencap -p > $d/09-home-reminder.png
    tap_text "Open Vela Maps"; sleep 8; adb exec-out screencap -p > $d/10-vela.png
    echo "maps-get: after Open Vela Maps, in front: $(in_front)"
    adb shell am force-stop $VELA
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null
    sleep 4; adb shell input swipe 160 420 160 120 400; sleep 1.5; adb exec-out screencap -p > $d/11-home-after.png
    has_text "Open Vela Maps" && echo "maps-get: the reminder is STILL on Home" || echo "maps-get: the reminder is gone, as it should"

    # Home's own card: the setup is done and Vela is gone again. Left from the setup list with the
    # map still to get, Home brings the card into sight by itself.
    adb uninstall $VELA >/dev/null 2>&1
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen setup >/dev/null
    sleep 5; adb exec-out screencap -p > $d/11-setup-again.png
    tap_text "Done"; sleep 3; adb exec-out screencap -p > $d/11-home-from-setup.png
    has_text "Get Vela Maps" && echo "maps-get: left the setup list with the map to get, Home's card is in sight by itself" || echo "maps-get: Home's card is NOT in sight after the setup list"
    # Opened again Home starts at its top, the car's state first. With no network:
    adb shell am force-stop "$PKG"
    adb shell cmd connectivity airplane-mode enable; sleep 4
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null
    sleep 5; adb exec-out screencap -p > $d/12-home.png
    # A card's buttons can sit under Home's bar at the bottom: scrolled into sight before each look.
    scroll_to "Get Vela Maps" && echo "maps-get: Home offers Vela Maps" || echo "maps-get: NO offer on Home"
    adb exec-out screencap -p > $d/13-home-card.png
    tap_text "Get Vela Maps"; sleep 10
    scroll_to "Try again" && echo "maps-get: with no network it says so, with another try" || echo "maps-get: NO word about the network"
    adb exec-out screencap -p > $d/14-no-network.png
    adb shell cmd connectivity airplane-mode disable; sleep 15
    # Another try, and the network goes half way through it. The runner brings the file in under four
    # seconds, and the emulator's "network speed" doesn't slow it (two runs said so), so the cut goes
    # by myCar's own log: a second after the line that says the file is being fetched. The second run
    # of this shot cut it before the first byte, which is "couldn't reach GitHub".
    got=$(adb logcat -d -s myCar | grep -c "maps: getting")
    tap_text "Try again"
    for i in $(seq 1 40); do
        [ "$(adb logcat -d -s myCar | grep -c "maps: getting")" -gt "$got" ] && break
        sleep 0.25
    done
    sleep 1
    adb shell cmd connectivity airplane-mode enable
    adb exec-out screencap -p > $d/15-downloading.png
    # A read that hangs gives up after its 30 seconds.
    for i in $(seq 1 12); do
        has_text "Try again" && break
        in_front | grep -q "$PKG/" || break
        sleep 3
    done
    scroll_to "Try again"; adb exec-out screencap -p > $d/15-cut.png
    if has_like "stopped before the end"; then
        echo "maps-get: cut half way, it says the download stopped"
    elif ! in_front | grep -q "$PKG/" || has_text "Install Vela Maps"; then
        # Not a fault: the whole file was here before the network went. myCar starts over for the next try.
        echo "maps-get: the file was here before the network went, nothing to cut this time"
        adb shell am force-stop "$PKG"
        adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 5
    else
        echo "maps-get: cut half way, NO word that the download stopped"
    fi
    adb shell cmd connectivity airplane-mode disable; sleep 15
    # Another try, stopped with myCar's own Cancel if it's still going (on the runner the file is here in a few seconds).
    scroll_to "Try again" || scroll_to "Get Vela Maps"
    tap_text "Try again" || tap_text "Get Vela Maps"; tap_text "Cancel"
    sleep 2; adb exec-out screencap -p > $d/16-cancelled.png
    echo "maps-get: after Cancel, in front: $(in_front)"
    # The offer's buttons can sit under Home's bar: looked for, not only read off the screen as it is.
    if in_front | grep -q "$PKG/" && scroll_to "Get Vela Maps" >/dev/null; then
        echo "maps-get: the download stopped with Cancel, the offer is back"
        # Once more, to the end: Android's question, answered no, leaves the file ready in myCar.
        tap_text "Get Vela Maps"
        installer_up 20 || echo "maps-get: Android's installer never came up the second time"
        sleep 2; adb exec-out screencap -p > $d/16-android-asks.png
        tap_text "Cancel" || tap_text "CANCEL"; sleep 3
    fi
    scroll_to "Install Vela Maps" && echo "maps-get: after Android's Cancel the file is ready, with Install" || echo "maps-get: NOT ready after Android's Cancel (in front: $(in_front))"
    adb exec-out screencap -p > $d/16-ready.png
    scroll_to "Not now" && tap_text "Not now"; sleep 2
    adb exec-out screencap -p > $d/16-not-now.png
    has_text "Get Vela Maps" && echo "maps-get: Not now LEFT the offer on Home" || echo "maps-get: Not now put the card away with one tap"
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null
    sleep 5; adb exec-out screencap -p > $d/17-home-later.png
    scroll_to "Get Vela Maps" >/dev/null && echo "maps-get: the card is BACK after Not now" || echo "maps-get: passed over, the card stays away"
    # ...and the setup list still has it, for whoever goes back.
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen setup >/dev/null
    sleep 5; scroll_to "Get Vela Maps" && adb exec-out screencap -p > $d/18-setup-later.png

    adb logcat -d -s myCar > $d/log.txt
    adb logcat -d -b crash > $d/crash.txt 2>&1
    echo "--- maps on the phone ---"
    grep -h "maps: " $d/log-install.txt $d/log.txt | cut -c1-230 | sort -u | head -40
    grep -h "FATAL\|AndroidRuntime" $d/crash.txt | head -6
    [ -s $d/crash.txt ] || echo "maps-get: no crash"
    adb shell am force-stop "$PKG"
    vela_back
}

maps_show() {
    case " ${ONLY:-} " in *" maps-show "*) ;; *) return ;; esac
    adb uninstall $VELA >/dev/null 2>&1
    local script="wait:7000;snap:1-no-map;tapText:Show on the phone;wait:2000;snap:2-look-at-the-phone;wait:8000;snap:3-button-back"
    EXTRA="--es script '$script'" shoot maps-show 1920 720 240 "" \
        "sleep 8; adb exec-out screencap -p > previews/maps-show/phone.png; adb shell input swipe 160 420 160 120 400; sleep 1.5; adb exec-out screencap -p > previews/maps-show/phone-card.png"
    echo "--- show on the phone ---"
    grep -h "asked the phone\|could not open myCar" previews/maps-show/log.txt previews/maps-show/stream.txt 2>/dev/null | cut -c1-200 | head -4
    echo "maps-show: in front on the phone: $(in_front)"
    vela_back
}
# After maps-get when both are named: the setup is done then, and the phone opens on Home.
maps_get
maps_show
