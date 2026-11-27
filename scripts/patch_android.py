"""Ajusta el proyecto Android generado por Capacitor: versión, permisos de alarmas exactas y vibración."""
import json, os, re

ver = json.load(open('package.json'))['version']
code = 100 + int(os.environ.get('RUN_NUMBER', '1'))

g = 'android/app/build.gradle'
s = open(g).read()
s = re.sub(r'versionCode \d+', f'versionCode {code}', s, count=1)
s = re.sub(r'versionName "[^"]*"', f'versionName "{ver}"', s, count=1)
open(g, 'w').write(s)

m = 'android/app/src/main/AndroidManifest.xml'
s = open(m).read()
extra = ''
for perm in ('android.permission.USE_EXACT_ALARM', 'android.permission.VIBRATE'):
    if perm not in s:
        extra += f'    <uses-permission android:name="{perm}" />\n'
s = s.replace('</manifest>', extra + '</manifest>', 1)
open(m, 'w').write(s)
print(f'Android listo: versión {ver} ({code})')
