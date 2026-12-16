#!/usr/bin/env bash
# Installe l'appli sur le téléphone virtuel, la manipule et prend des captures.
set -u
mkdir -p captures; P=app.ricochet
cap() { adb exec-out screencap -p > "captures/$1.png"; echo "capture $1"; }
taille=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); L=${taille%x*}; H=${taille#*x}; echo "écran $L x $H"
toucher() { # touche l'élément dont le texte ou la description correspond
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1
  xy=$(python3 - "$1" <<'PY'
import re,sys
t=open('u.xml',encoding='utf-8').read()
for n in re.findall(r'<node [^>]*>',t):
    if f'text="{sys.argv[1]}"' in n or f'content-desc="{sys.argv[1]}"' in n:
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
); if [ -z "$xy" ]; then echo "ABSENT : $1"; else adb shell input tap $xy; fi; }
adb install -r "$1" || exit 1
adb logcat -c; adb shell am start -W -n $P/.MainActivity | tee captures/demarrage.txt
adb shell am force-stop $P; sleep 1; adb shell am start -W -n $P/.MainActivity | tee -a captures/demarrage.txt
sleep 3; cap 01-aujourdhui
adb shell dumpsys gfxinfo $P reset >/dev/null
adb shell input swipe $((L/2)) $((H*55/100)) $((L/2)) $((H*25/100)) 500 & sleep .55; cap 02-glisse; wait; sleep 2; cap 03-deuxieme
toucher Garder; sleep 2; toucher "Histoire précédente"; sleep 2
toucher "Faire ricocher"; sleep .5; cap 04-saut; sleep 3; cap 05-rebond
for i in 1 2 3; do toucher Rebondir; sleep 3; done; cap 06-fin-ricochet
adb shell input keyevent BACK; sleep 3; cap 07-retour
toucher "Mes ondes"; sleep 3; cap 08-ondes
toucher Verrouillage; sleep 3; cap 09-verrouillage
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile" > captures/fluidite.txt; cat captures/fluidite.txt
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
toucher "Afficher l’encart"; sleep 3; cap 10-encart-allume
adb shell cmd statusbar expand-notifications; sleep 3; cap 11-volet; adb shell cmd statusbar collapse; sleep 1
adb shell locksettings set-disabled false
verrouiller() { adb shell input keyevent SLEEP; sleep 2; adb shell input keyevent WAKEUP; sleep 3; }
verrouiller; cap 12-ecran-verrouille
toucher Expand; sleep 2; cap 13-encart-ouvert
toucher Suivante; sleep 3; cap 14-encart-suivante
adb shell wm dismiss-keyguard; sleep 2; adb shell input swipe $((L/2)) $((H*80/100)) $((L/2)) $((H*20/100)) 200; sleep 2
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; toucher Verrouillage; sleep 3; toucher "Choisir le fond vivant"; sleep 5
toucher "Set wallpaper"; sleep 3; cap 15-fond-choix
toucher "Home and lock screens"; toucher "Home screen and lock screen"; sleep 4
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; toucher Verrouillage; sleep 3; toucher "Retirer l’encart"; sleep 1
adb shell settings put secure lockscreen_use_double_line_clock 0
verrouiller; cap 16-fond-verrouille
adb logcat -d -s AndroidRuntime:E > captures/plantages.txt; cat captures/plantages.txt
! grep -q "Process: $P" captures/plantages.txt
