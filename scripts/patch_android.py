"""Ajusta el proyecto Android generado por Capacitor: versión, permisos (alarmas exactas, vibración, calendario),
el conector nativo del calendario, el de la huella (androidx.biometric), la lectura de texto en imágenes
(ML Kit) y la opción «Compartir › Agenda ZUMA» para imágenes y textos."""
import glob, json, os, re, shutil

ver = json.load(open('package.json'))['version']
code = 100 + int(os.environ.get('RUN_NUMBER', '1'))

g = 'android/app/build.gradle'
s = open(g).read()
s = re.sub(r'versionCode \d+', f'versionCode {code}', s, count=1)
s = re.sub(r'versionName "[^"]*"', f'versionName "{ver}"', s, count=1)
for dep in ('androidx.biometric:biometric:1.1.0', 'com.google.mlkit:text-recognition:16.0.1'):
    if dep.rsplit(':', 1)[0] not in s:
        s, n = re.subn(r'\ndependencies \{\n', '\ndependencies {\n    implementation "' + dep + '"\n', s, count=1)
        if n != 1:
            raise SystemExit('No encontré el bloque dependencies de app/build.gradle')
# solo procesadores de teléfonos (ARM): evita ~23 MB de librerías x86 de ML Kit
if 'abiFilters' not in s:
    s, n = re.subn(r'(defaultConfig \{\n)', r"\1        ndk { abiFilters 'arm64-v8a', 'armeabi-v7a' }\n", s, count=1)
    if n != 1:
        raise SystemExit('No encontré defaultConfig en app/build.gradle')
open(g, 'w').write(s)

m = 'android/app/src/main/AndroidManifest.xml'
s = open(m).read()
extra = ''
for perm in ('android.permission.USE_EXACT_ALARM', 'android.permission.VIBRATE',
             'android.permission.READ_CALENDAR', 'android.permission.WRITE_CALENDAR'):
    if perm not in s:
        extra += f'    <uses-permission android:name="{perm}" />\n'
s = s.replace('</manifest>', extra + '</manifest>', 1)
if 'android.intent.action.SEND' not in s:
    share = ''.join(
        '            <intent-filter>\n'
        '                <action android:name="android.intent.action.SEND" />\n'
        '                <category android:name="android.intent.category.DEFAULT" />\n'
        f'                <data android:mimeType="{mt}" />\n'
        '            </intent-filter>\n' for mt in ('image/*', 'text/plain'))
    s, n = re.subn(r'(\n\s*</activity>)', '\n' + share.rstrip('\n') + r'\1', s, count=1)
    if n != 1:
        raise SystemExit('No encontré la actividad principal en AndroidManifest.xml')
open(m, 'w').write(s)
dst = 'android/app/src/main/java/pe/zumaingenieros/agenda'
os.makedirs(dst, exist_ok=True)
for f in glob.glob('android-src/*.java'):
    shutil.copy(f, dst)
print(f'Android listo: versión {ver} ({code})')
