# Sourced by car-preview.sh (its helpers: shoot, PKG, ACT). Only when named: "whats-new".
#
# This version's What's new as after an update: on the car screen at 1920x720 and 800x480 (CarWhatsNew,
# due when the notes last shown are the version before's, car_whats_new_seen_code, as update-channel sets
# it), and the phone's What's new (--es screen whats_new) in English, Italian and pirate Italian. In
# whats-new/: car-*.png with their logs, phone-<language>.png.
whats_new() {
    case " ${ONLY:-} " in *" whats-new "*) ;; *) return ;; esac
    local d=previews/whats-new code lang
    mkdir -p $d
    code=$(sed -nE 's/.*versionCode = ([0-9]+).*/\1/p' app/build.gradle.kts | head -1)
    # The car screen once, so that the notes shown are noted (a new install notes nothing).
    adb shell am force-stop "$PKG"
    adb shell "am start -n $ACT --ei w 800 --ei h 480 --ei dpi 160 --ez skipIntro true --es taps ''" >/dev/null
    sleep 10
    wn_due() {   # the notes noted as the version before's: What's new is due again
        adb shell am force-stop "$PKG"
        adb shell "run-as $PKG sed -i 's#name=\"car_whats_new_seen_code\">[0-9]*<#name=\"car_whats_new_seen_code\">$((code - 1))<#' shared_prefs/mycar_settings.xml"
        echo "whats-new: noted before: $(adb shell run-as "$PKG" cat shared_prefs/mycar_settings.xml | grep -o 'car_whats_new_seen_code">[0-9]*' | tr -d '\r') (this build: $code)"
    }
    wn_due
    # Then the list scrolled to its end: from 0.8.7 the car shows only the version's own lines, and under them a
    # line that points to the phone for the rest (car-*-end.png).
    EXTRA="--ez skipIntro false --es script 'wait:6000;snap:car-1920x720;wait:2000;snap:car-1920x720-later;drag:960,500,960,140,400;wait:600;drag:960,500,960,140,400;wait:800;snap:car-1920x720-end'" \
        shoot whats-new 1920 720 240 "" "sleep 10"
    mv -f $d/log.txt $d/car-1920x720-log.txt 2>/dev/null
    wn_due
    EXTRA="--ez skipIntro false --es script 'wait:6000;snap:car-800x480;drag:400,330,400,110,400;wait:600;drag:400,330,400,110,400;wait:600;drag:400,330,400,110,400;wait:800;snap:car-800x480-end'" shoot whats-new 800 480 160 "" "sleep 10"
    mv -f $d/log.txt $d/car-800x480-log.txt 2>/dev/null
    # The phone's What's new: this version's notes on top.
    for lang in en-US it it-XP; do
        adb shell am force-stop "$PKG"
        adb shell cmd locale set-app-locales "$PKG" --locales "$lang"
        adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" --es screen whats_new >/dev/null
        sleep 6
        adb exec-out screencap -p > "$d/phone-$lang.png"
    done
    adb shell cmd locale set-app-locales "$PKG" --locales en-US
    adb shell am force-stop "$PKG"
    echo "whats-new: $(ls $d | tr '\n' ' ')"
}
whats_new
