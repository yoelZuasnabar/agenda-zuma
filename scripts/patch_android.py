"""Ajusta el proyecto Android generado por Capacitor: versión, permisos (alarmas exactas, vibración, calendario),
el conector nativo del calendario y el de la huella (androidx.biometric)."""
import glob, json, os, re, shutil

ver = json.load(open('package.json'))['version']
code = 100 + int(os.environ.get('RUN_NUMBER', '1'))

g = 'android/app/build.gradle'
s = open(g).read()
s = re.sub(r'versionCode \d+', f'versionCode {code}', s, count=1)
s = re.sub(r'versionName "[^"]*"', f'versionName "{ver}"', s, count=1)
if 'androidx.biometric:biometric' not in s:
    s, n = re.subn(r'\ndependencies \{\n', '\ndependencies {\n    implementation "androidx.biometric:biometric:1.1.0"\n', s, count=1)
    if n != 1:
        raise SystemExit('No encontré el bloque dependencies de app/build.gradle')
open(g, 'w').write(s)

m = 'android/app/src/main/AndroidManifest.xml'
s = open(m).read()
extra = ''
for perm in ('android.permission.USE_EXACT_ALARM', 'android.permission.VIBRATE',
             'android.permission.READ_CALENDAR', 'android.permission.WRITE_CALENDAR'):
    if perm not in s:
        extra += f'    <uses-permission android:name="{perm}" />\n'
s = s.replace('</manifest>', extra + '</manifest>', 1)
open(m, 'w').write(s)
dst = 'android/app/src/main/java/pe/zumaingenieros/agenda'
os.makedirs(dst, exist_ok=True)
for f in glob.glob('android-src/*.java'):
    shutil.copy(f, dst)
print(f'Android listo: versión {ver} ({code})')
