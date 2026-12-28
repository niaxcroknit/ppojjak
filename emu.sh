set -x
pip install -q pillow
s() { adb exec-out screencap -p > /tmp/s$1.png; python3 -c "
from PIL import Image;import io,base64
m=Image.open('/tmp/s$1.png').convert('RGB');m=m.resize((330,m.height*330//m.width));b=io.BytesIO();m.save(b,'JPEG',quality=55);print('IMG','ppojjak-$1',base64.b64encode(b.getvalue()).decode(),'END')"; }
adb install -r /tmp/app.apk
adb shell pm grant com.ppojjak.spaceescape android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n com.ppojjak.spaceescape/.MainActivity
sleep 12
sleep 25
s 1
sleep 10
s 2

adb shell pidof com.ppojjak.spaceescape && echo ALIVE
adb logcat -d | grep -E 'FATAL EXCEPTION|AndroidRuntime: |I/Ads|W/Ads|E/Ads| Ads  ' | tail -40
