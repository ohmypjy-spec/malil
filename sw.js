// 인터넷이 없어도 화면이 열리게 한다. 새 버전이 있으면 새 버전을 먼저 쓴다.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(clients.claim()));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin || u.pathname.endsWith('.apk')) return;
  e.respondWith(fetch(e.request).then(r => { if (r.ok) { const c = r.clone(); e.waitUntil(caches.open('malil').then(k => k.put(e.request, c))); } return r; }).catch(() => caches.match(e.request)));
});
