# Sourced by car-preview.sh, after locked-audio (its helpers: drive, tap_start). Only when named:
# "roger-status".
#
# Roger in the status bar (StatusIcon): the phone's screen, its status bar on top, with myCar's own
# notifications, for each look (StatusIconReceiver): before (the icons from before Roger), roger (Roger as
# the small icon), chip (from Android 16, the drive's notification promoted: Roger in a chip beside the
# clock), chip-text (the chip with "myCar"). Each: the drive's notification alone (1), beside the red chip
# of the audio's screen share (3: the drive with the car's audio through myCar), and the yes kept after the
# drive (5); 2, 4 and 6 are the shade. In roger-status/<look>/, with Android's flags for myCar's
# notifications (notifications-*.txt: PROMOTED_ONGOING among the flags). At a phone's size, 1080x2400.
RS=previews/roger-status
SI_RX="$PKG/io.github.sirionero.mycar.debug.StatusIconReceiver"
si() { adb shell am broadcast -n "$SI_RX" --es op "$@" >/dev/null; }
rs_shot() {   # rs_shot <file>: the screen, then the shade pulled down
    adb exec-out screencap -p > "$1.png"
    adb shell cmd statusbar expand-notifications; sleep 2
    adb exec-out screencap -p > "$1-shade.png"
    adb shell cmd statusbar collapse; sleep 1
}
rs_flags() {   # rs_flags <look> <step>: myCar's notifications as Android keeps them
    adb shell dumpsys notification --noredact > $RS/$1/notifications-$2.txt 2>&1
    echo "roger-status [$1] $2: $(grep -oE "pkg=$PKG [^:]* id=[0-9]+|flags=0x[0-9a-f]+" $RS/$1/notifications-$2.txt | paste -sd' ' | cut -c1-400)"
}
rs_look() {   # rs_look <look>
    local d=$RS/$1
    mkdir -p $d
    echo "=== roger-status [$1]"
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 8
    si look --es look "$1"
    drive keep --es keep reboot
    # Android's question for the entire screen, one tap (tap_start): kept "Until the phone restarts", from
    # Android 16 the rule would ask for one app after myCar's note (kept-previews shoots that one).
    drive question --es question screen
    # The drive's notification, as when a car arrives with myCar on the phone's screen.
    si drive; sleep 4
    adb shell input keyevent KEYCODE_HOME; sleep 4
    rs_shot $d/1-drive
    rs_flags "$1" 1-drive
    # The car's audio through myCar: Android's question from myCar's screen, then the red chip beside.
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 3
    drive start; sleep 5
    tap_start; sleep 8
    adb shell input keyevent KEYCODE_HOME; sleep 4
    rs_shot $d/3-drive-audio
    rs_flags "$1" 3-drive-audio
    # The drive ends: the yes kept.
    drive end; si end; sleep 5
    rs_shot $d/5-kept
    rs_flags "$1" 5-kept
    drive stop; sleep 3
    drive question --es question rule
}
roger_status() {
    case " ${ONLY:-} " in *" roger-status "*) ;; *) return ;; esac
    rm -rf $RS; mkdir -p $RS
    adb shell pm grant "$PKG" android.permission.RECORD_AUDIO || true
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
    echo "roger-status: Android has POST_PROMOTED_NOTIFICATIONS: $(adb shell pm list permissions 2>/dev/null | grep -c POST_PROMOTED_NOTIFICATIONS)"
    echo "roger-status: myCar's: $(adb shell dumpsys package "$PKG" | grep -m1 POST_PROMOTED | tr -d '\r' | sed 's/^ *//')"
    # A phone's size: on the emulator's own small screen the status bar has room for one chip only.
    adb shell wm size 1080x2400; adb shell wm density 420; sleep 4
    adb logcat -c
    local look
    for look in before roger chip chip-text; do rs_look $look; done
    adb shell wm size reset; adb shell wm density reset; sleep 2
    adb logcat -d -s myCar > $RS/log.txt
    adb logcat -d -b crash > $RS/crash.txt 2>&1
    grep -hE "debug status icon|session: |audio: (Android|capturing|the kept)" $RS/log.txt | cut -c1-200 | head -60
    grep -h "FATAL\|AndroidRuntime" $RS/crash.txt || echo "roger-status: no crash"
}
roger_status
