# Sourced by car-preview.sh, after kept-previews (its helpers: drive, tap_start, kp_shot, kp_shade, kp_types,
# projection_state, PIN, A11Y_SERVICE, TONE_PKG). Only when named: "red-chip".
#
# Android's red sign of a shared screen, and what it does to the other notifications, at a phone's size
# (1080x2400). A message from another app (.github/tone-app, a channel that alerts, so that its icon goes in
# the status bar) is up before each step, so each shot says whether its icon stays in the status bar. In
# red-chip/<case>/, the screen and the shade (*.png, *.xml), myCar's notifications as Android keeps them, and
# Android's projection state at each step.
#   1-roger: the drive's notification with Roger and no chip (Android 16's promotion not asked: what a normal
#      ongoing notification looks like, as OwnTracks' does), then asked (Roger's chip beside the clock).
#   2-allowed: PROJECT_MEDIA allowed (as from a computer) and myCar's accessibility service on, so that the yes
#      kept is in effect "During the drive" (KeptYesRules.inEffect), here for 20 s instead of 10 minutes: no
#      question at the drive, the red sign during it, after it, after the 20 s, and at a next drive with the
#      phone locked by a PIN. Without WRITE_SECURE_SETTINGS: the other app's message in the shade.
#   3-allowed-wss: the same with WRITE_SECURE_SETTINGS (ScreenShareGuard): the other app's message in the shade.
RC=previews/red-chip
SI_RX="$PKG/io.github.sirionero.mycar.debug.StatusIconReceiver"
rc_si() { adb shell am broadcast -n "$SI_RX" --es op "$@" >/dev/null; }
rc_message() {   # another app's message, alerting: its icon in the status bar
    adb shell am start -n "$TONE_PKG/.Tone" --es title "'Red chip test'" --es message "'Private preview text 4711'" >/dev/null
    sleep 2
    adb shell input keyevent KEYCODE_HOME; sleep 2
}
# The screen (its top is the status bar), and the notifications Android keeps.
rc_bar() {   # rc_bar <dir> <step>
    adb exec-out screencap -p > "$1/$2.png"
    adb shell dumpsys notification --noredact > "$1/notifications-$2.txt" 2>&1
    echo "red-chip [$(basename "$1")] $2: myCar's: $(grep -oE "pkg=$PKG [^:]* id=[0-9]+|flags=0x[0-9a-f]+" "$1/notifications-$2.txt" | paste -sd' ' | cut -c1-300)"
}
# The shade with the other app's message: whether its title and its text are drawn.
rc_shade() {
    adb shell cmd statusbar expand-notifications; sleep 2
    kp_shot "$1"
    local title=no text=no
    grep -qF "Red chip test" "$1.xml" && title=yes
    grep -qF "Private preview text 4711" "$1.xml" && text=yes
    echo "red-chip [$(basename "$(dirname "$1")")] $(basename "$1"): the other app's message - title drawn: $title, text drawn: $text"
    adb shell cmd statusbar collapse; sleep 1
}
rc_question() {   # whether Android's question is on the screen
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb shell cat /sdcard/ui.xml > "$1.xml"
    if grep -qE 'text="(Share screen|Start now|Start|Next|Share one app|A single app)"|Share your screen|start recording or casting' "$1.xml"; then
        echo "red-chip [$2]: Android's question IS on the screen"
    else
        echo "red-chip [$2]: no question on the screen"
    fi
}
rc_roger() {
    local d=$RC/1-roger look
    mkdir -p $d
    echo "=== red-chip [1-roger]"
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 8
    adb shell input keyevent KEYCODE_HOME; sleep 2
    rc_message
    rc_bar $d 1-message-only
    for look in roger chip; do
        # The drive's notification as a car arriving gives it: myCar on the phone's screen (a foreground
        # service starts from there), then Home.
        adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 3
        rc_si look --es look $look
        rc_si drive; sleep 4
        adb shell input keyevent KEYCODE_HOME; sleep 3
        rc_bar $d 2-$look
        rc_shade $d/2-$look-shade
        rc_si end; sleep 3
    done
    rc_si look --es look roger
}
rc_allowed() {   # rc_allowed <case> <wss: yes|no>
    local d=$RC/$1 since
    mkdir -p $d
    echo "=== red-chip [$1]: PROJECT_MEDIA allowed, accessibility on, WRITE_SECURE_SETTINGS: $2"
    adb shell am force-stop "$PKG"
    adb shell appops set "$PKG" PROJECT_MEDIA allow
    adb shell settings put secure enabled_accessibility_services $A11Y_SERVICE
    adb shell settings put secure accessibility_enabled 1
    adb shell settings put global disable_screen_share_protections_for_apps_and_notifications 0
    if [ "$2" = yes ]; then
        adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    else
        adb shell pm revoke "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    fi
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 8
    # "Until the phone restarts", as set on the phone; in effect "During the drive", here 20 s.
    drive keep --es keep reboot --el ms 20000
    drive question --es question rule
    adb shell input keyevent KEYCODE_HOME; sleep 2
    rc_message
    rc_bar $d 1-before
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    echo "red-chip [$1]: the drive asks for the car's audio, myCar not on the phone's screen"
    drive start; sleep 3
    rc_question $d/2-asked "$1"
    sleep 7
    rc_bar $d 3-drive
    echo "red-chip [$1]: protections off now: $(adb shell settings get global disable_screen_share_protections_for_apps_and_notifications | tr -d '\r')"
    rc_shade $d/3-drive-shade
    drive state; sleep 1
    projection_state $d/projection-3-drive.txt
    echo "red-chip [$1]: the drive ends"
    drive end; sleep 5
    rc_bar $d 4-ended
    drive state; sleep 1
    projection_state $d/projection-4-ended.txt
    sleep 25
    rc_bar $d 5-after-20s
    drive state; sleep 1
    projection_state $d/projection-5-after-20s.txt
    echo "red-chip [$1]: protections off now: $(adb shell settings get global disable_screen_share_protections_for_apps_and_notifications | tr -d '\r')"
    echo "red-chip [$1]: the next drive, the phone locked by a PIN"
    adb shell locksettings set-pin $PIN
    adb shell input keyevent KEYCODE_SLEEP; sleep 10
    drive start; sleep 12
    adb shell input keyevent KEYCODE_WAKEUP; sleep 2
    adb exec-out screencap -p > $d/6-locked-drive.png
    drive state; sleep 1
    projection_state $d/projection-6-locked-drive.txt
    adb shell input text $PIN; adb shell input keyevent KEYCODE_ENTER; sleep 3
    adb shell locksettings clear --old $PIN || true
    adb shell wm dismiss-keyguard || true
    sleep 2
    rc_bar $d 7-locked-drive-unlocked
    drive end; sleep 3
    drive stop; sleep 3
    adb logcat -d -t "$since" -s myCar > $d/log.txt
    echo "red-chip [$1]: questions asked: $(grep -c "Android's question asked" $d/log.txt); $(grep -hE "audio: (Android|capturing|a drive|the kept|asking|screen share)" $d/log.txt | cut -c34-170 | paste -sd'|' | cut -c1-1500)"
}
red_chip() {
    case " ${ONLY:-} " in *" red-chip "*) ;; *) return ;; esac
    rm -rf $RC; mkdir -p $RC
    if ! adb shell pm list packages "$TONE_PKG" | grep -q "$TONE_PKG"; then
        if bash .github/tone-app/build.sh "$RC/tone.apk" > $RC/tone-build.txt 2>&1; then adb install -r -g "$RC/tone.apk" >/dev/null; fi
        rm -f "$RC/tone.apk"
    fi
    adb shell pm grant "$PKG" android.permission.RECORD_AUDIO || true
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
    adb shell wm size 1080x2400; adb shell wm density 420; sleep 4
    echo "red-chip: Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"
    adb logcat -c
    rc_roger
    rc_allowed 2-allowed no
    rc_allowed 3-allowed-wss yes
    adb shell appops set "$PKG" PROJECT_MEDIA default
    adb shell settings delete secure enabled_accessibility_services
    adb shell settings put secure accessibility_enabled 0
    adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    adb shell wm size reset; adb shell wm density reset; sleep 2
    adb logcat -d -s myCar > $RC/log.txt
    adb logcat -d -b crash > $RC/crash.txt 2>&1
    adb logcat -d -s SNPC > $RC/snpc.txt 2>&1
    echo "red-chip: SystemUI's protection: $(grep -hE "Screen share protections|projection" $RC/snpc.txt | cut -c19-150 | sort | uniq -c | paste -sd'|' | cut -c1-600)"
    grep -h "FATAL\|AndroidRuntime" $RC/crash.txt || echo "red-chip: no crash"
}
red_chip
