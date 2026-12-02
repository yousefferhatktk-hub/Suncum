#!/bin/bash
# Emülatörde duman testi: kur, aç, çökme var mı bak, ekran görüntüsü al.
set -x
OUT=$GITHUB_WORKSPACE/android-cikti
BT=$(ls -d $ANDROID_HOME/build-tools/* | sort -V | tail -n1)
keytool -genkeypair -alias t -keyalg RSA -keysize 2048 -validity 1 -keystore /tmp/t.jks -storepass testtest -keypass testtest -dname CN=test
$BT/zipalign -f 4 $OUT/SunucuPaneli-imzasiz.apk /tmp/a.apk
$BT/apksigner sign --ks /tmp/t.jks --ks-pass pass:testtest --out /tmp/test.apk /tmp/a.apk
adb install -r /tmp/test.apk || exit 1
adb shell pm grant com.sunucupaneli.app android.permission.POST_NOTIFICATIONS || true
adb logcat -c
P=com.sunucupaneli.app/.MainActivity
adb shell am start -W -n $P; sleep 6
adb exec-out screencap -p > $OUT/test-giris.png
adb shell am force-stop com.sunucupaneli.app
adb shell am start -W -n $P --ez ornek true; sleep 6
adb exec-out screencap -p > $OUT/test-ana.png
# QR bağlantısı (deep link): geçersiz sunucu -> giriş ekranında hata görünmeli, çökmemeli
adb shell am force-stop com.sunucupaneli.app
adb shell am start -W -a android.intent.action.VIEW -d "'sunucupaneli://baglan?s=gecersiz.invalid&t=abcdefghijklmnop'"; sleep 10
adb exec-out screencap -p > $OUT/test-qr-baglan.png
# Yönetim ekranları (örnek veriyle; sunucu yok)
for f in siteler dosyalar sohbet; do
  adb shell am force-stop com.sunucupaneli.app
  adb shell am start -W -n $P --es panel64 "$(base64 -w0 $GITHUB_WORKSPACE/android/ci/ornek/$f.json)"; sleep 5
  adb exec-out screencap -p > $OUT/test-panel-$f.png
done
adb shell "cmd uimode night yes"; sleep 2
adb shell am force-stop com.sunucupaneli.app
adb shell am start -W -n $P --ez ornek true; sleep 6
adb exec-out screencap -p > $OUT/test-ana-karanlik.png
# Arka plan denetim işi zamanlanabiliyor mu (giriş olmadan hemen biter)
adb shell cmd jobscheduler run -f com.sunucupaneli.app 1 || true
sleep 3
adb logcat -d > /tmp/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime" -A 25 /tmp/logcat.txt > $OUT/test-cokme.txt || true
if [ -s $OUT/test-cokme.txt ]; then echo "SONUC: COKTU" > $OUT/test-sonuc.txt; else echo "SONUC: TAMAM" > $OUT/test-sonuc.txt; fi
cat $OUT/test-sonuc.txt
