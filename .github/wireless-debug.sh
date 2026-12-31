# Sourced by car-preview.sh, after red-chip (its helpers: tap_text, tap_match, has_text, scroll_to, kp_shot).
# Only when named: "wireless-debug".
#
# Android's Wireless debugging on the emulator, as a driver turns it on: Developer options, Wireless
# debugging, Android's question for the Wi-Fi network, "Pair device with pairing code". Whether it can be
# turned on (it wants a Wi-Fi network), the code and the port Android shows, and whether a pairing and a
# connection over TLS work through the phone's own loopback (127.0.0.1), the way an app on the phone
# reaches them: here the runner's adb, through adb forward (the forwarded port lands on the phone's
# 127.0.0.1). In wireless-debug/: the screens (*.png, *.xml), what each step says.
WD=previews/wireless-debug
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
wireless_debug_runner() {
    local code port tls out
    adb shell settings put global development_settings_enabled 1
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
    tap_text "Wireless debugging" || { scroll_to "Wireless debugging" && tap_text "Wireless debugging"; }
    sleep 4
    kp_shot $WD/03-wireless-debugging
    echo "wireless-debug: on the screen: $(grep -oE 'text="[^"]+"' $WD/03-wireless-debugging.xml | sed 's/^text=//' | tr '\n' ' ' | cut -c1-500)"
    tap_text "Pair device with pairing code" || { scroll_to "Pair device with pairing code" && tap_text "Pair device with pairing code"; }
    sleep 4
    kp_shot $WD/04-pairing-code
    code=$(wd_code $WD/04-pairing-code.xml)
    port=$(wd_port $WD/04-pairing-code.xml)
    echo "wireless-debug: the pairing dialog: code ${code:+six digits} ${code:-NONE}, port ${port:-NONE}"
    tls=$(adb shell getprop service.adb.tls.port | tr -d '\r')
    if [ -n "$code" ] && [ -n "$port" ]; then
        adb forward tcp:15555 tcp:$port
        out=$(timeout 60 "$ADB_BIN" pair 127.0.0.1:15555 "$code" 2>&1)
        echo "wireless-debug: the runner's adb pair through the phone's 127.0.0.1: $out" | sed "s/$code/<code>/g"
        adb forward --remove tcp:15555 || true
        sleep 3
        kp_shot $WD/05-after-pairing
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
wireless_debug() {
    case " ${ONLY:-} " in *" wireless-debug "*) ;; *) return ;; esac
    rm -rf $WD; mkdir -p $WD
    adb logcat -c
    wireless_debug_runner
    adb logcat -d -s AdbDebuggingManager adbd > $WD/adb-log.txt 2>&1
    echo "wireless-debug: Android's log: $(grep -hiE "pair|tls|wifi|key" $WD/adb-log.txt | cut -c19-160 | tail -20 | paste -sd'|' | cut -c1-1500)"
    adb shell settings put global adb_wifi_enabled 0
}
wireless_debug
