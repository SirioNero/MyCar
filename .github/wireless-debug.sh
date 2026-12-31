# Sourced by car-preview.sh, after red-chip (its helpers: tap_text, tap_match, has_text, scroll_to, kp_shot).
# Only when named: "wireless-debug". Then myCar's own way (ui/NoComputerScreen.kt, adb/): Start on its screen,
# Wireless debugging's pairing window opened as a driver does, the code read from it and typed in myCar's
# notification, the two commands, what Android holds after, the paired devices and Forget; then "Take them back"
# the same way. The code is masked in what's published.
#
# Android's Wireless debugging on the emulator, as a driver turns it on: Developer options, Wireless
# debugging, Android's question for the Wi-Fi network, "Pair device with pairing code". Whether it can be
# turned on (it wants a Wi-Fi network), the code and the port Android shows, and whether a pairing and a
# connection over TLS work through the phone's own loopback (127.0.0.1), the way an app on the phone
# reaches them: here the runner's adb, through adb forward (the forwarded port lands on the phone's
# 127.0.0.1). In wireless-debug/: the screens (*.png, *.xml), what each step says.
WD=previews/wireless-debug
# myCar's screen is long: down to its buttons at the bottom, a bigger step at a time than scroll_to's.
wd_scroll_to() {   # wd_scroll_to <text>
    local i
    for i in $(seq 1 30); do
        has_text "$1" && return 0
        adb shell input swipe 160 520 160 200 300; sleep 1
    done
    echo "wireless-debug: $1 never came into sight"; return 1
}
wd_dev_options() {
    adb shell am start -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS --es ":settings:fragment_args_key" toggle_adb_wireless >/dev/null
    sleep 4
}
wd_code() {   # the six digits of the pairing dialog, from its dump
    tr '>' '\n' < "$1" | grep -oE 'text="[0-9]{6}"' | head -1 | grep -oE '[0-9]{6}'
}
wd_port() {   # "IP address & Port" of the pairing dialog: the port after the address
    tr '>' '\n' < "$1" | grep -oE 'text="[0-9.]+:[0-9]+"' | head -1 | grep -oE ':[0-9]+' | tr -d ':'
}
# The code, wherever a shot shows it: painted over in the picture (ImageMagick on the runner; without it the
# picture isn't kept), written <code> in the dump. A shot that doesn't show it is left as it is.
wd_cover() {   # wd_cover <shot> <code>
    local b=$1 c=$2 box
    [ -n "$c" ] && [ -f "$b.xml" ] || return 0
    grep -q "$c" "$b.xml" || return 0
    box=$(tr '>' '\n' < "$b.xml" | grep "text=\"[^\"]*$c" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 | grep -oE '[0-9]+' | paste -sd' ')
    if [ -n "$box" ] && command -v convert >/dev/null; then
        set -- $box
        convert "$b.png" -fill black -draw "rectangle $1,$2 $3,$4" "$b.png"
    else
        rm -f "$b.png"
    fi
    sed -i "s/$c/<code>/g" "$b.xml"
}
# Developer options turned on as a driver does it: seven taps on Build number in About phone. On Android 14 the
# setting written with adb left Developer options' own page switched off (no activity for its intent).
wd_enable_dev() {
    local b
    adb shell am start -a android.settings.DEVICE_INFO_SETTINGS >/dev/null; sleep 3
    wd_scroll_to "Build number" >/dev/null 2>&1
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    b=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -m1 -F 'text="Build number"' |
        sed -nE 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/p')
    if [ -n "$b" ]; then
        set -- $b
        local i
        for i in 1 2 3 4 5 6 7 8; do adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )); sleep 0.3; done
        sleep 2
    else
        echo "wireless-debug: no Build number in About phone"
    fi
    adb shell input keyevent KEYCODE_BACK; sleep 1
    echo "wireless-debug: Developer options: $(adb shell settings get global development_settings_enabled | tr -d '\r'), their page: $(adb shell cmd package query-activities -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS 2>/dev/null | grep -c 'name=')"
}
wireless_debug_runner() {
    local code port tls out
    adb shell settings put global development_settings_enabled 1
    wd_enable_dev
    echo "wireless-debug: Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r')), ro.adb.secure=$(adb shell getprop ro.adb.secure | tr -d '\r'), build type $(adb shell getprop ro.build.type | tr -d '\r')"
    echo "wireless-debug: Wi-Fi: $(adb shell cmd wifi status 2>&1 | head -4 | tr -d '\r' | paste -sd'|' | cut -c1-300)"
    echo "wireless-debug: addresses: $(adb shell ip -4 -o addr 2>&1 | tr -d '\r' | awk '{print $2" "$4}' | paste -sd'|')"
    wd_dev_options
    kp_shot $WD/01-developer-options
    # The switch, as a driver taps it: Android asks first about the Wi-Fi network.
    adb shell settings put global adb_wifi_enabled 1; sleep 4
    kp_shot $WD/02-network-question
    echo "wireless-debug: on the screen: $(grep -oE 'text="[^"]+"' $WD/02-network-question.xml | sed 's/^text=//' | tr '\n' ' ' | cut -c1-400)"
    tap_text "Always allow on this network" || true
    tap_text "Allow" || tap_text "ALLOW" || true
    sleep 5
    echo "wireless-debug: adb_wifi_enabled=$(adb shell settings get global adb_wifi_enabled | tr -d '\r'), TLS port=$(adb shell getprop service.adb.tls.port | tr -d '\r')"
    wd_dev_options
    tap_text "Wireless debugging" || { wd_scroll_to "Wireless debugging" && tap_text "Wireless debugging"; }
    sleep 4
    kp_shot $WD/03-wireless-debugging
    echo "wireless-debug: on the screen: $(grep -oE 'text="[^"]+"' $WD/03-wireless-debugging.xml | sed 's/^text=//' | tr '\n' ' ' | cut -c1-500)"
    tap_text "Pair device with pairing code" || { wd_scroll_to "Pair device with pairing code" && tap_text "Pair device with pairing code"; }
    sleep 4
    kp_shot $WD/04-pairing-code
    code=$(wd_code $WD/04-pairing-code.xml)
    port=$(wd_port $WD/04-pairing-code.xml)
    wd_cover $WD/04-pairing-code "$code"
    echo "wireless-debug: the pairing dialog: code $([ -n "$code" ] && echo "six digits" || echo NONE), port ${port:-NONE}"
    tls=$(adb shell getprop service.adb.tls.port | tr -d '\r')
    if [ -n "$code" ] && [ -n "$port" ]; then
        adb forward tcp:15555 tcp:$port
        out=$(timeout 60 "$ADB_BIN" pair 127.0.0.1:15555 "$code" 2>&1)
        echo "wireless-debug: the runner's adb pair through the phone's 127.0.0.1: $out" | sed "s/$code/<code>/g"
        adb forward --remove tcp:15555 || true
        sleep 3
        kp_shot $WD/05-after-pairing
        wd_cover $WD/05-after-pairing "$code"
        if [ -n "$tls" ] && [ "$tls" != 0 ]; then
            adb forward tcp:15556 tcp:$tls
            out=$(timeout 60 "$ADB_BIN" connect 127.0.0.1:15556 2>&1)
            echo "wireless-debug: the runner's adb connect through the phone's 127.0.0.1: $out"
            sleep 2
            echo "wireless-debug: devices: $(timeout 30 "$ADB_BIN" devices | tail -n +2 | paste -sd'|')"
            echo "wireless-debug: over TLS, id: $(timeout 30 "$ADB_BIN" -s 127.0.0.1:15556 shell id 2>&1 | tr -d '\r')"
            timeout 30 "$ADB_BIN" disconnect 127.0.0.1:15556 >/dev/null 2>&1 || true
            sleep 2
            adb forward --remove tcp:15556 || true
        fi
        adb shell input keyevent KEYCODE_BACK; sleep 2
        kp_shot $WD/06-paired-devices
        echo "wireless-debug: on the screen: $(grep -oE 'text="[^"]+"' $WD/06-paired-devices.xml | sed 's/^text=//' | tr '\n' ' ' | cut -c1-500)"
    fi
    echo "wireless-debug: devices at the end: $(timeout 30 "$ADB_BIN" devices | tail -n +2 | paste -sd'|')"
}
# What myCar holds, as Android says.
wd_held() {
    local media wss
    media=$(adb shell appops get "$PKG" PROJECT_MEDIA 2>&1 | tr -d '\r' | head -1)
    wss=$(adb shell dumpsys package "$PKG" | tr -d '\r' | grep -c 'android.permission.WRITE_SECURE_SETTINGS: granted=true')
    echo "PROJECT_MEDIA: ${media:-none}; WRITE_SECURE_SETTINGS granted: $([ "${wss:-0}" -gt 0 ] && echo yes || echo no)"
}
# Android's pairing window open, as a driver opens it: Wireless debugging's screen, its pairing row.
wd_open_pairing() {   # wd_open_pairing <dir> <step>
    local d=$1
    wd_dev_options
    tap_text "Wireless debugging" || { wd_scroll_to "Wireless debugging" && tap_text "Wireless debugging"; }
    sleep 4
    kp_shot $d/$2-wireless-debugging
    tap_text "Pair device with pairing code" || { wd_scroll_to "Pair device with pairing code" && tap_text "Pair device with pairing code"; }
    sleep 4
    kp_shot $d/$2-pairing-window
}
# The code typed in myCar's notification, over Android's window: the shade, "Type the code", the digits, Send.
wd_type_code() {   # wd_type_code <dir> <step> <code>
    local d=$1
    adb shell cmd statusbar expand-notifications; sleep 3
    kp_shot $d/$2-shade
    if wd_note_actions; then tap_text "Type the code"; else echo "wireless-debug: no Type the code in the shade: $(adb shell cat /sdcard/ui.xml | grep -oE 'text="[^"]+"' | head -20 | paste -sd' ' | cut -c1-500)"; fi
    sleep 2
    adb shell input text "$3"; sleep 1
    kp_shot $d/$2-typed
    wd_cover $d/$2-typed "$3"
    tap_match 'content-desc="Send"' || adb shell input keyevent KEYCODE_ENTER
    sleep 2
    kp_shot $d/$2-sent
    wd_cover $d/$2-sent "$3"
}
# myCar's notification, its actions in sight: the shade may show it folded.
wd_note_actions() {
    has_text "Type the code" && return 0
    tap_match 'content-desc="Expand"' >/dev/null 2>&1 && sleep 2
    has_text "Type the code"
}
# myCar's notification at the end of a run: its title.
wd_wait_note() {   # wd_wait_note <dir> <step>
    local t
    for t in 1 2 3 4 5 6 7 8 9 10 11 12; do
        sleep 3
        adb shell dumpsys notification --noredact 2>/dev/null | tr -d '\r' | grep -A60 "pkg=$PKG user=UserHandle{0} id=61 " | grep -m1 -oE "android.title=String \([^)]*\)" > $1/$2-title.txt
        grep -qE "Done|didn.t work|One of the two" $1/$2-title.txt && break
    done
    echo "wireless-debug [myCar]: myCar's notification: $(cat $1/$2-title.txt) after $((t * 3)) s"
}
# A run of myCar's own: Start (or Take them back) on its screen, then Android's side as a driver does it.
wd_mycar() {   # wd_mycar <step> <button text>
    local d=$WD/mycar code port since
    mkdir -p $d
    echo "=== wireless-debug [myCar]: $2"
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    # A fresh start: the debug build opens the screen named in its first intent only.
    adb shell am force-stop "$PKG"
    adb shell am force-stop "$TONE_PKG" >/dev/null 2>&1 || true
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen no_computer >/dev/null; sleep 6
    kp_shot $d/$1-01-screen
    wd_scroll_to "$2" && tap_text "$2"
    sleep 4
    kp_shot $d/$1-02-after-start
    echo "wireless-debug [myCar]: after $2, in front: $(adb shell dumpsys activity activities | tr -d '\r' | grep -m1 -E 'topResumedActivity|mResumedActivity' | grep -oE '[a-z.]+/[A-Za-z.]+' | head -1)"
    wd_open_pairing $d $1-03
    code=$(wd_code $d/$1-03-pairing-window.xml)
    port=$(wd_port $d/$1-03-pairing-window.xml)
    wd_cover $d/$1-03-pairing-window "$code"
    echo "wireless-debug [myCar]: the pairing window: code $([ -n "$code" ] && echo "six digits" || echo NONE)"
    [ -n "$code" ] || return
    wd_type_code $d $1-04 "$code"
    # myCar finds the window, pairs, runs the two commands: its notification says when it's done.
    wd_wait_note $d $1
    # myCar's search for the window (mDNS) may find nothing here: the code and the port, as its message says then.
    if grep -q "didn.t work" $d/$1-title.txt && adb logcat -d -t "$since" -s myCar | grep -q "no pairing window found" && [ -n "$port" ]; then
        echo "wireless-debug [myCar]: no window found by myCar's search: the code and the port typed, as myCar's message says"
        wd_type_code $d $1-04b "$code $port"
        wd_wait_note $d $1
    fi
    # What Android keeps of the reply: SystemUI may show a sent reply under the notification.
    echo "wireless-debug [myCar]: the code in Android's record of myCar's notifications: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "$code") lines"
    adb shell cmd statusbar expand-notifications; sleep 2
    kp_shot $d/$1-05-shade-done
    wd_cover $d/$1-05-shade-done "$code"
    adb shell cmd statusbar collapse; sleep 1
    echo "wireless-debug [myCar]: now $(wd_held)"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen no_computer >/dev/null; sleep 4
    kp_shot $d/$1-06-screen-done
    echo "wireless-debug [myCar]: on myCar's screen: $(grep -oE 'text="[^"]+"' $d/$1-06-screen-done.xml | head -12 | paste -sd' ' | cut -c1-700)"
    adb logcat -d -t "$since" -s myCar > $d/$1-log.txt
    echo "wireless-debug [myCar]: $(grep -h "wireless debugging:" $d/$1-log.txt | cut -c34-200 | paste -sd'|')"
    echo "wireless-debug [myCar]: the code in myCar's log: $(grep -c "$code" $d/$1-log.txt) lines"
    adb shell run-as "$PKG" sh -c 'cat files/*.log' 2>/dev/null > $d/$1-files-log.txt
    echo "wireless-debug [myCar]: the code in myCar's log files: $(grep -c "$code" $d/$1-files-log.txt) lines"
    rm -f $d/$1-files-log.txt
    # The paired devices, and myCar forgotten as the screen says.
    wd_dev_options
    tap_text "Wireless debugging" || { wd_scroll_to "Wireless debugging" && tap_text "Wireless debugging"; }
    sleep 3
    scroll_to "myCar" >/dev/null 2>&1
    kp_shot $d/$1-07-paired-devices
    if tap_text "myCar"; then
        sleep 3
        kp_shot $d/$1-08-myCar
        tap_text "Forget" || tap_text "FORGET"
        sleep 3
        kp_shot $d/$1-09-forgotten
        echo "wireless-debug [myCar]: after Forget, on the screen: $(grep -c 'text="myCar"' $d/$1-09-forgotten.xml) myCar"
    fi
}
wireless_debug() {
    case " ${ONLY:-} " in *" wireless-debug "*) ;; *) return ;; esac
    rm -rf $WD; mkdir -p $WD
    adb logcat -c
    wireless_debug_runner
    # myCar's own way: as on a driver's phone, neither permission held to begin with.
    adb shell pm revoke "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    adb shell appops set "$PKG" PROJECT_MEDIA default
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
    echo "wireless-debug [myCar]: before: $(wd_held)"
    local pid
    pid=$(adb shell pidof "$PKG" | tr -d '\r')
    wd_mycar 1-give "Start"
    wd_mycar 2-take-back "Take them back"
    echo "wireless-debug [myCar]: myCar's process: before ${pid:-none}, after $(adb shell pidof "$PKG" | tr -d '\r')"
    adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    # Android itself writes the pairing code in its log (AdbDebuggingManager, "updateUIPairCode"): not published.
    adb logcat -d -s AdbDebuggingManager adbd | sed -E 's/(PairCode: )[0-9]+/\1<code>/' > $WD/adb-log.txt 2>&1
    echo "wireless-debug: Android's log: $(grep -hiE "pair|tls|wifi|key|shell" $WD/adb-log.txt | cut -c19-160 | tail -30 | paste -sd'|' | cut -c1-2500)"
    adb shell settings put global adb_wifi_enabled 0
}
wireless_debug
