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
toucher Écrans; sleep 3; cap 09-verrouillage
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
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; toucher Écrans; sleep 3; toucher "Fond vivant"; sleep 5
toucher "Set wallpaper"; sleep 3; cap 15-fond-choix
toucher "Home screen and lock screen"; sleep 4
adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; toucher Écrans; sleep 3; toucher "Retirer l’encart"; sleep 1
adb shell settings put secure lockscreen_use_double_line_clock 0
verrouiller; cap 16-fond-verrouille
adb shell wm dismiss-keyguard; sleep 2
for w in "Onde ronde" "Coin d’onde" "Histoire" "Question" "Mes ondes"; do
  adb shell am start -n $P/.MainActivity >/dev/null; sleep 3; toucher Écrans; sleep 2; toucher Widgets; sleep 2
  [ "$w" = "Onde ronde" ] && cap 17-choix-widget
  # dans la liste, la dernière occurrence est celle de la fenêtre de choix
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1
  adb shell input tap $(python3 -c "
import re,sys
t=open('u.xml',encoding='utf-8').read(); r=[n for n in re.findall(r'<node [^>]*>',t) if 'text=\"$w\"' in n][-1]
a=list(map(int,re.search(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',r).groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2)"); sleep 3
  [ "$w" = "Histoire" ] && cap 18-apercu-widget
  toucher "Add to home screen"; toucher "Add automatically"; sleep 2
done
adb shell input keyevent HOME; sleep 4; cap 19-accueil-1
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1
adb shell input swipe $((L*85/100)) $((H/2)) $((L*15/100)) $((H/2)) 200; sleep 3; cap 20-accueil-2
R=$(adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml u.xml >/dev/null 2>&1; grep -oE 'content-desc="Répondre [0-9]+"' u.xml | head -1 | sed 's/content-desc="//;s/"//')
echo "question : $R"; [ -n "$R" ] && { toucher "$R"; sleep 3; cap 21-question-repondue; }
adb root >/dev/null; sleep 3; echo "LIVRAISON : $(adb shell ls -l /data/data/$P/files/histoires.json) $(adb logcat -d -s Ricochet | tail -2 | tr '\n' ' ')"
adb shell "echo abime > /data/data/$P/files/histoires.json"; adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3; echo "LIVRAISON abîmée : $(adb shell pidof $P)"
# d'autres dates : un jour écrit, puis un jour sans contenu
adb root >/dev/null; sleep 3; adb shell settings put global auto_time 0
adb shell date 010509002027.00 >/dev/null; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null; sleep 2
adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3; cap 22-cinq-janvier
toucher "Faire ricocher"; sleep 4; cap 23-ricochet-janvier
adb shell input keyevent HOME; sleep 3; adb shell input swipe $((L*85/100)) $((H/2)) $((L*15/100)) $((H/2)) 200; sleep 3; cap 24-question-janvier
adb shell date 030109002027.00 >/dev/null; adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity >/dev/null; sleep 3; cap 25-mars-sans-contenu
adb logcat -d -s AndroidRuntime:E > captures/plantages.txt; cat captures/plantages.txt
! grep -q "Process: $P" captures/plantages.txt
