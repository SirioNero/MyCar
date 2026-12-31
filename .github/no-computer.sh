# Sourced by car-preview.sh, after wireless-debug (its helpers: tap_text, has_text, kp_shot, wd_scroll_to).
# Only when named: "no-computer". Permissions without a computer (ui/NoComputerScreen.kt) in each of its states,
# with nothing run (--es noComputerState, ui/NoComputerPreview.kt), for the aesthetics supervisor: from the top to
# the bottom with nothing started, in English, Italian and German at 320x640 and in English at 1080x2400; the top
# and the bottom of every other state; Settings > Connection with its section, and Remember my choice with the
# permission given once and myCar touch off. In no-computer/<language>-<state>/: a shot per swipe.
NC=previews/no-computer
nc_open() {   # nc_open [state]
    adb shell am force-stop "$PKG"
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen no_computer ${1:+--es noComputerState $1} >/dev/null
    sleep 5
}
nc_swipe() {   # a long step down, whatever the screen's size
    local w h
    read -r w h < <(adb shell wm size | tr -d '\r' | tail -1 | sed -E 's/.*: ([0-9]+)x([0-9]+)/\1 \2/')
    adb shell input swipe $((w / 2)) $((h * 13 / 16)) $((w / 2)) $((h * 5 / 16)) 400
    sleep 1
}
nc_scroll_shots() {   # nc_scroll_shots <dir> [max]: a shot per swipe, until the screen stops moving
    local d=$1 i prev=""
    mkdir -p $d
    for i in $(seq -w 1 ${2:-16}); do
        kp_shot $d/$i
        if [ -n "$prev" ] && [ "$(grep -oE 'text="[^"]+"' $d/$i.xml)" = "$(grep -oE 'text="[^"]+"' $prev)" ]; then
            rm -f $d/$i.png $d/$i.xml; break
        fi
        prev=$d/$i.xml
        nc_swipe
    done
    echo "no-computer [$(basename $d)]: $(ls $d/*.png 2>/dev/null | wc -l) shots"
}
nc_top_bottom() {   # nc_top_bottom <dir> <state>: the top, then the bottom
    local d=$1
    mkdir -p $d
    nc_open $2
    kp_shot $d/1-top
    echo "no-computer [$(basename $d)]: on top: $(grep -oE 'text="[^"]+"' $d/1-top.xml | sed -n '2,6p' | paste -sd' ' | cut -c1-400)"
    local i
    for i in $(seq 1 24); do nc_swipe; done
    kp_shot $d/2-bottom
}
no_computer() {
    case " ${ONLY:-} " in *" no-computer "*) ;; *) return ;; esac
    rm -rf $NC; mkdir -p $NC
    adb logcat -c
    adb shell settings put global development_settings_enabled 1
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
    adb shell pm revoke "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    adb shell appops set "$PKG" PROJECT_MEDIA default
    local lang state
    for lang in en it de; do
        adb shell cmd locale set-app-locales "$PKG" --locales $lang
        nc_open
        nc_scroll_shots $NC/$lang-idle
    done
    adb shell cmd locale set-app-locales "$PKG" --locales en
    for state in waiting working done partly taken-back failed failed-command gone; do
        nc_top_bottom $NC/en-$state $state
    done
    adb shell cmd locale set-app-locales "$PKG" --locales it
    for state in waiting done failed-command; do
        nc_top_bottom $NC/it-$state $state
    done
    adb shell cmd locale set-app-locales "$PKG" --locales de
    nc_top_bottom $NC/de-done done
    # A phone's size.
    adb shell cmd locale set-app-locales "$PKG" --locales en
    adb shell wm size 1080x2400; adb shell wm density 420; sleep 3
    nc_open
    nc_scroll_shots $NC/en-idle-1080x2400
    nc_open waiting
    kp_shot $NC/en-waiting-1080x2400
    adb shell wm size reset; adb shell wm density reset; sleep 3
    # Settings > Connection: the section, then Remember my choice with Android's question answered with no window
    # (the permission given once) and myCar touch off.
    adb shell appops set "$PKG" PROJECT_MEDIA allow
    adb shell settings delete secure enabled_accessibility_services >/dev/null 2>&1 || true
    for lang in en it; do
        adb shell cmd locale set-app-locales "$PKG" --locales $lang
        adb shell am force-stop "$PKG"
        adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen settings >/dev/null; sleep 5
        tap_text "$([ $lang = it ] && echo Connessione || echo Connection)" || true
        sleep 3
        nc_scroll_shots $NC/$lang-connection 12
    done
    adb shell appops set "$PKG" PROJECT_MEDIA default
    adb shell cmd locale set-app-locales "$PKG" --locales en
    adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime: Process: $PKG" | head -5 > $NC/crash.txt
    echo "no-computer: $(if [ -s $NC/crash.txt ]; then echo "A CRASH: $(head -3 $NC/crash.txt | paste -sd'|')"; else echo "no crash"; fi)"
}
no_computer
