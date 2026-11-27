# Agenda ZUMA · ZUMA Ingenieros

**Web:** https://yoelzuasnabar.github.io/agenda-zuma/ · **App Android:** https://github.com/yoelZuasnabar/agenda-zuma/releases/latest/download/agenda-zuma.apk

Agenda diaria instalable (aplicación web) con recordatorios, notificaciones, anotaciones del día, corrector de ortografía y gramática, parte diario en PDF y exportación a calendario (.ics).

## Publicarla en GitHub Pages (gratis)

1. En GitHub crea un repositorio público llamado `agenda-zuma`.
2. Sube **todos los archivos de esta carpeta** a la raíz del repositorio (Add file › Upload files), sin carpetas intermedias.
3. Ve a Settings › Pages › Build and deployment › Source: **Deploy from a branch**, rama `main`, carpeta `/ (root)`, y guarda.
4. En uno o dos minutos queda en `https://TU-USUARIO.github.io/agenda-zuma/`.

## Instalarla en el celular

Abre esa dirección en Chrome y toca **Instalar** (o ⋮ › Instalar aplicación). Queda con el ícono de ZUMA, a pantalla completa y funciona sin internet.

## Actualizar a una versión nueva

Reemplaza los archivos y cambia el número de `VERSION` en `sw.js`. La app avisará «Hay una versión nueva» y se actualiza con un toque. Los datos no se pierden.

## Datos

Todo se guarda en el teléfono (sin servidores). Usa Ajustes › Descargar respaldo para guardar una copia. La «Revisión avanzada» del corrector envía el texto al servicio LanguageTool solo cuando tocas ese botón.

## App Android (alarmas reales)

Cada cambio en `main` compila la app Android con GitHub Actions (`.github/workflows/android.yml`) y la publica en Releases como `agenda-zuma.apk`. Las alarmas se programan en el teléfono y suenan aunque la app esté cerrada.

Desde la versión 3.2, la app Android puede guardar las actividades con hora en el calendario del teléfono (Google o Samsung) y mantenerlas al día: si cambias o borras una actividad, también cambia en el calendario. Se activa en Ajustes › Calendario del teléfono. El código nativo está en `android-src/`.

La firma usa dos secretos del repositorio (Settings › Secrets and variables › Actions): `ANDROID_KEYSTORE_B64` (el archivo de firma en base64) y `ANDROID_KEYSTORE_PASS` (su contraseña). Guarda ese archivo y la contraseña en un lugar seguro: sin ellos no se pueden publicar actualizaciones de la misma app.
