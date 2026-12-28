# Sourced by car-preview.sh, after locked-audio (its helpers: drive, tap_start, tap_text, tap_match,
# has_text, projection_state, PIN). Only when named: "kept-previews".
#
# Android's yes to the audio question, kept after a drive ("Remember my choice"), hides the text of other
# apps' notifications from Android 15: SystemUI protects them during a share of the whole screen and
# spares a share of a single app (SensitiveNotificationProtectionControllerImpl: the launch cookie). Here
# myCar's WRITE_SECURE_SETTINGS is taken away (the CI's install grants it, and with it myCar lifts the
# protection, ScreenShareGuard), as on a driver's phone. The question as the rule asks it (KeptYesRules.oneApp):
# kept "During the drive", the whole screen; kept "Until the phone restarts", from Android 16 myCar's own note
# first (OneAppQuestionDialog), then Android's choice with one app put first. On Android 15 also one app forced
# (--es question app): what the rule leaves out there, where Android used to refuse the capture's service the
# microphone every time (see the microphone's type, below).
# A tone plays from another app (.github/tone-app) so the bench sink says whether its sound is taken. For each,
# in kept-previews/<case>/: the question and what was tapped (with the count of taps), the shade with a
# message from another app while the yes is kept, Android's projection state at each step, the app picked
# closed from the recents (one app), and the next drive with the phone locked by a PIN.
#
# The microphone's type of the capture's service (kp_mic, kp_types): with one app shared the answer reaches
# myCar with the app picked in front, and Android gives a service that type only with myCar in front; without
# it voice can't hear through the phone's microphone with the phone locked. So the service comes up at Next
# on myCar's note (AudioCaptureService.waitForAnswer). Each case says what types the service holds, as Android
# keeps them (dumpsys activity services: 20 is the projection's, 80 the microphone's, A0 both): one app twice
# more, as it is; the answer handled 1.5 s late (AudioQuestion.testAnswerLateMs), the app picked surely in
# front; the same with the service not brought up for the answer (testNoWait: as it was before, the type
# refused), and then myCar's screen again, where the service takes the type; Android's question cancelled,
# where nothing may stay on. In the two late cases, with the phone locked by a PIN, the phone's microphone is
# opened as voice opens it (the debug op "mic"): Android says whether it silences it for myCar. The emulator
# can't run voice itself (its library is for arm64 phones only).
KP=previews/kept-previews
TONE_PKG=io.github.sirionero.tone
kp_taps=0
kp_tap_text() { tap_text "$1" && kp_taps=$((kp_taps + 1)); }
kp_tap_match() { tap_match "$1" && kp_taps=$((kp_taps + 1)); }
# The capture's service as Android keeps it: in the foreground or not, its types, whether it was started in a
# state that allows the microphone ("gone" when there's none).
kp_types() {
    local out
    out=$(adb shell dumpsys activity services "$PKG/io.github.sirionero.mycar.audio.AudioCaptureService" 2>/dev/null | tr -d '\r' |
        grep -E "isForeground=|[Aa]llowWhileInUse|AllowWiu" | sed -E 's/^ *//; s/ foregroundNoti=.*//' | cut -c1-120 | paste -sd'|')
    echo "${out:-gone}"
}
kp_lock() { adb shell locksettings set-pin $PIN; adb shell input keyevent KEYCODE_SLEEP; sleep 8; }
# The PIN typed as a driver would, then no lock left for what follows (as kp_case does after its locked drive).
kp_unlock() {
    adb shell input keyevent KEYCODE_WAKEUP; sleep 2
    adb shell input text $PIN; adb shell input keyevent KEYCODE_ENTER; sleep 3
    adb shell locksettings clear --old $PIN || true
    adb shell wm dismiss-keyguard || true
    sleep 2
}
# The phone locked, the phone's microphone opened as voice opens it: what Android says of it.
kp_mic_locked() {   # kp_mic_locked <case> <when>
    local since
    kp_lock
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    drive mic; sleep 5
    echo "kept-previews [$1]: the phone locked, $2: $(adb logcat -d -t "$since" -s myCar | grep -h "the phone's microphone" | sed 's/.*the phone.s microphone: //' | tail -1)"
    kp_unlock
}
kp_shot() {   # the screen and what's on it
    adb exec-out screencap -p > "$1.png"
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb shell cat /sdcard/ui.xml > "$1.xml"
}
# The shade with the other app's message: whether its title and its text are drawn.
kp_shade() {
    adb shell cmd statusbar expand-notifications; sleep 2
    kp_shot "$1"
    local title=no text=no
    grep -qF "Kept yes test" "$1.xml" && title=yes
    grep -qF "Private preview text 4711" "$1.xml" && text=yes
    echo "kept-previews: $(basename "$(dirname "$1")") $(basename "$1"): the other app's message - title drawn: $title, text drawn: $text"
    echo "kept-previews: on the shade: $(grep -oE 'text="[^"]+"' "$1.xml" | sed 's/^text=//' | tr '\n' ' ' | cut -c1-600)"
    adb shell cmd statusbar collapse; sleep 1
}
# Android's own choice: one app (if the whole screen is the one picked first, the list of choices),
# Next, then Settings in Android's list of apps.
kp_one_app() {
    local d=$1
    kp_app=1
    # One app is the choice Android shows first ("Share one app", "A single app" up to Android 15), unless
    # the list shows the whole screen.
    if ! has_text "Share one app" && ! has_text "A single app"; then
        kp_tap_match 'class="android.widget.Spinner"'
        sleep 2; kp_shot $d/01b-choices
        kp_tap_text "Share one app" || kp_tap_text "A single app"
        sleep 2; kp_shot $d/01c-one-app
    fi
    # "Next" from Android 16, "Start" before.
    kp_tap_text "Next" || kp_tap_match 'resource-id="android:id/button1"'
    sleep 4
    kp_shot $d/02-apps
    kp_tap_text "Settings" || kp_tap_match 'content-desc="Settings"'
    sleep 2
}
kp_case() {   # kp_case <name> <keep: drive|hours|reboot> <question: rule|app|screen>
    local d=$KP/$1 since task
    mkdir -p $d
    kp_taps=0
    kp_app=0
    echo "=== kept-previews [$1]: the yes kept: $2, the question: $3"
    adb shell am force-stop "$PKG"
    # Settings in the recents, for Android's list of apps to share.
    adb shell am start -n com.android.settings/.Settings >/dev/null; sleep 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 8
    drive keep --es keep "$2"
    drive question --es question "$3"
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    drive start; sleep 5
    kp_shot $d/01-question
    # myCar's own note before Android's question offers one app.
    if has_text "Android will ask what to share"; then
        echo "kept-previews [$1]: myCar's note before Android's question"
        kp_tap_text "Next"; sleep 3
        kp_shot $d/01a-android
    fi
    if has_text "Share one app" || has_text "A single app"; then
        kp_one_app $d
    else
        tap_start && kp_taps=$((kp_taps + 1))
    fi
    sleep 10
    kp_shot $d/03-after
    echo "kept-previews [$1]: taps on Android's question: $kp_taps"
    echo "kept-previews [$1]: the capture's service: $(kp_types)"
    drive state; sleep 1
    projection_state $d/projection-1-drive.txt
    adb logcat -d -t "$since" -s myCar > $d/log-drive.txt
    echo "kept-previews [$1]: the drive: $(grep -hE 'audio: (capturing|Android)' $d/log-drive.txt | cut -c1-140 | tr '\n' '|')"
    echo "kept-previews [$1]: the sound taken: $(grep -hE 'bench sink: [0-9]+ chunks' $d/log-drive.txt | tail -2 | cut -c1-170 | tr '\n' '|')"
    echo "kept-previews [$1]: the drive ends, the yes kept"
    drive end; sleep 4
    drive state; sleep 1
    projection_state $d/projection-2-kept.txt
    adb shell input keyevent KEYCODE_HOME; sleep 2
    # A message from another app, as an app's own notification that alerts (the shell's are never hidden: a
    # core uid, and Android 17 folds the silent ones away).
    adb shell am start -n "$TONE_PKG/.Tone" --es title "'Kept yes test'" --es message "'Private preview text 4711'" >/dev/null
    sleep 2
    kp_shot $d/04-home
    kp_shade $d/05-shade
    if [ "$kp_app" = 1 ]; then
        echo "kept-previews [$1]: the app picked (Settings) closed from the recents"
        adb shell am stack list > $d/tasks-before.txt 2>&1
        task=$(awk '/RootTask id=/{match($0,/RootTask id=[0-9]+/); id=substr($0,RSTART+12,RLENGTH-12)} /com\.android\.settings/{print id; exit}' $d/tasks-before.txt)
        if [ -n "$task" ]; then
            adb shell am stack remove "$task"; sleep 4
            adb shell am stack list > $d/tasks-after.txt 2>&1
            echo "kept-previews [$1]: Settings in the tasks after: $(grep -c 'com.android.settings' $d/tasks-after.txt)"
        else
            echo "kept-previews [$1]: no task of Settings to close (tasks-before.txt)"
        fi
        drive state; sleep 1
        projection_state $d/projection-3-closed.txt
        kp_shade $d/05b-shade-closed
    fi
    echo "kept-previews [$1]: the phone locked by a PIN, then the next drive"
    adb shell locksettings set-pin $PIN
    adb shell input keyevent KEYCODE_SLEEP; sleep 30
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    drive start; sleep 14
    drive state; sleep 1
    projection_state $d/projection-4-locked-drive.txt
    adb logcat -d -t "$since" -s myCar > $d/log-next-drive.txt
    echo "kept-previews [$1]: the next drive: $(grep -c "Android's question asked" $d/log-next-drive.txt) questions; $(grep -hE 'audio: (capturing|a drive|the kept)' $d/log-next-drive.txt | cut -c1-170 | tr '\n' '|')"
    echo "kept-previews [$1]: the sound taken: $(grep -hE 'bench sink: [0-9]+ chunks' $d/log-next-drive.txt | tail -1 | cut -c1-170)"
    adb shell input keyevent KEYCODE_WAKEUP; sleep 2
    kp_shot $d/06-locked-drive
    drive end; sleep 3
    adb shell input text $PIN; adb shell input keyevent KEYCODE_ENTER; sleep 3
    adb shell locksettings clear --old $PIN || true
    adb shell wm dismiss-keyguard || true
    drive stop; sleep 3
    drive state
    projection_state $d/projection-5-stopped.txt
}
# kp_mic <name> <late ms> <wait: true|false> [again|cancel]: one app, and the types of the capture's service.
# again: then myCar's screen once more; cancel: Android's question cancelled instead of answered.
kp_mic() {
    local d=$KP/$1 since
    mkdir -p $d
    kp_taps=0
    echo "=== kept-previews [$1]: one app, the answer handled $2 ms late, the service up for the answer: $3 ${4:-}"
    adb shell am force-stop "$PKG"
    # Awake and with no lock left by the case before: behind a lock myCar's question waits, and nothing is tried.
    adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
    adb shell am start -n com.android.settings/.Settings >/dev/null; sleep 3
    adb shell input keyevent KEYCODE_HOME; sleep 1
    adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 8
    drive keep --es keep reboot
    # One app whatever the Android: the rule asks for it from Android 16.
    drive question --es question app
    drive answer --el late "$2" --ez wait "$3"
    since=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
    drive start; sleep 5
    if ! has_text "Android will ask what to share"; then
        # Said, so that a case which tried nothing can't be read as one that passed.
        kp_shot $d/00-no-note
        echo "kept-previews [$1]: NOT TRIED - myCar's note isn't on the screen: $(adb logcat -d -t "$since" -s myCar | grep -hE "audio: " | cut -c34-160 | paste -sd'|')"
        drive end; sleep 3
        drive stop; sleep 3
        return
    fi
    kp_tap_text "Next"; sleep 3
    echo "kept-previews [$1]: at Android's question: $(kp_types)"
    if [ "${4:-}" = cancel ]; then
        kp_shot $d/01-android
        kp_tap_text "Cancel" || adb shell input keyevent KEYCODE_BACK
        sleep 5
        echo "kept-previews [$1]: after Cancel: $(kp_types)"
        echo "kept-previews [$1]: myCar's notifications after Cancel: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -c "pkg=$PKG ")"
    else
        if has_text "Share one app" || has_text "A single app"; then kp_one_app $d; else tap_start && kp_taps=$((kp_taps + 1)); fi
        sleep 8
        kp_shot $d/03-after
        echo "kept-previews [$1]: taps: $kp_taps; after the answer: $(kp_types)"
        if [ "$2" != 0 ]; then kp_mic_locked "$1" "after the answer"; fi
        if [ "${4:-}" = again ]; then
            adb shell am start -n "$PKG/io.github.sirionero.mycar.MyCarActivity" >/dev/null; sleep 5
            echo "kept-previews [$1]: with myCar on the phone's screen again: $(kp_types)"
            adb shell input keyevent KEYCODE_HOME; sleep 2
            kp_mic_locked "$1" "after myCar's screen again"
        fi
    fi
    adb logcat -d -t "$since" -s myCar > $d/log.txt
    echo "kept-previews [$1]: $(grep -hE "audio: (Android (said|refused)|the capture's service|capturing|myCar is on|Android's question went|no answer)|debug drive: the answer" $d/log.txt | cut -c34-200 | paste -sd'|')"
    drive end; sleep 3
    drive stop; sleep 3
    echo "kept-previews [$1]: after Stop: $(kp_types)"
}
kept_previews() {
    case " ${ONLY:-} " in *" kept-previews "*) ;; *) return ;; esac
    rm -rf $KP; mkdir -p $KP
    if bash .github/tone-app/build.sh "$KP/tone.apk" > $KP/tone-build.txt 2>&1 && adb install -r -g "$KP/tone.apk" >/dev/null; then
        adb shell am start -n "$TONE_PKG/.Tone" >/dev/null; sleep 3
        echo "kept-previews: the tone app: $(tail -1 $KP/tone-build.txt); $(adb logcat -d -s Tone | grep -c playing) playing"
    else
        echo "kept-previews: no tone app (tone-build.txt):"; tail -5 $KP/tone-build.txt
    fi
    rm -f "$KP/tone.apk"
    adb shell pm revoke "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    adb shell settings put global disable_screen_share_protections_for_apps_and_notifications 0
    # Whether it is granted, not only asked for: a line with "granted=true" (taken away, Android lists none).
    local held
    held=$(adb shell dumpsys package "$PKG" | tr -d '\r' | grep -c 'android.permission.WRITE_SECURE_SETTINGS: granted=true' || true)
    echo "kept-previews: myCar holds WRITE_SECURE_SETTINGS: $([ "${held:-0}" -gt 0 ] && echo yes || echo no); protections off: $(adb shell settings get global disable_screen_share_protections_for_apps_and_notifications | tr -d '\r')"
    adb shell pm grant "$PKG" android.permission.RECORD_AUDIO || true
    adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
    adb logcat -c
    timeout 2400 "$ADB_BIN" logcat -v time -s myCar Tone > $KP/stream.txt 2>&1 &
    local streaming=$!
    kp_case 1-drive drive rule
    kp_case 2-reboot reboot rule
    if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" = 35 ]; then kp_case 3-app-on-15 reboot app; fi
    kp_mic 4-mic-again 0 true
    kp_mic 5-mic-once-more 0 true
    kp_mic 6-mic-late 1500 true
    kp_mic 7-mic-as-before 1500 false again
    kp_mic 8-mic-cancel 0 true cancel
    drive question --es question rule
    drive answer
    kill $streaming 2>/dev/null
    adb shell am stopservice -n "$TONE_PKG/.Tone\$Player" >/dev/null 2>&1 || true
    adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true
    adb logcat -d -s myCar > $KP/log.txt
    adb logcat -d -b crash > $KP/crash.txt 2>&1
    echo "--- kept-previews: what the log says ---"
    grep -hE "debug drive|audio: (Android|capturing|a drive|the kept|the capture's service|myCar is on|no answer|Stop|asking|myCar isn't|notifications|screen share)|bench sink: (started|stopped)" $KP/log.txt | cut -c1-220 | head -200
    grep -h "FATAL\|AndroidRuntime" $KP/crash.txt || echo "kept-previews: no crash"
}
kept_previews
