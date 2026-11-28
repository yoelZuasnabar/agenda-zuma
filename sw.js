/* Agenda ZUMA — service worker: funciona sin internet, se actualiza solo y maneja los botones de las notificaciones. */
const VERSION = 'agenda-zuma-3.4.0';
const ASSETS = [
  './', './index.html', './manifest.webmanifest', './jspdf.umd.min.js', './firebase-zuma.js',
  './icon-192.png', './icon-512.png', './icon-maskable-192.png', './icon-maskable-512.png',
  './badge-96.png', './apple-touch-icon.png', './favicon-32.png',
  './sc-nueva.png', './sc-notas.png', './sc-buscar.png',
  './sora-500.woff2', './sora-600.woff2', './sora-700.woff2',
  './plexsans-400.woff2', './plexsans-500.woff2', './plexsans-600.woff2',
  './plexmono-500.woff2', './plexmono-600.woff2'
];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(VERSION).then(c => c.addAll(ASSETS)));
});

self.addEventListener('activate', e => {
  e.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(k => k.startsWith('agenda-zuma-') && k !== VERSION).map(k => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('message', e => {
  if (e.data === 'skipWaiting') self.skipWaiting();
});

self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;
  if (req.mode === 'navigate') {
    e.respondWith(
      caches.match('./index.html').then(hit => hit || fetch(req)).catch(() => caches.match('./index.html'))
    );
    return;
  }
  e.respondWith(
    caches.match(req, { ignoreSearch: true }).then(hit => hit || fetch(req).then(res => {
      if (res && res.ok) { const copy = res.clone(); caches.open(VERSION).then(c => c.put(req, copy)); }
      return res;
    }))
  );
});

self.addEventListener('notificationclick', e => {
  const n = e.notification, d = n.data || {}, act = e.action;
  n.close();
  e.waitUntil((async () => {
    const wins = await self.clients.matchAll({ type: 'window', includeUncontrolled: true });
    const win = wins[0];
    if ((act === 'done' || act === 'snooze') && d.id) {
      if (win) { win.postMessage({ type: act, id: d.id, ds: d.ds, st: d.st }); return; }
      const q = new URLSearchParams({ a: act, id: d.id, ds: d.ds, st: String(d.st) });
      return self.clients.openWindow('./?' + q.toString());
    }
    if (win) return win.focus();
    return self.clients.openWindow('./');
  })());
});
