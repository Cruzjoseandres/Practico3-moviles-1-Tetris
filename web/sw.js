// Edición 1.2.0: activación explícita y conservación del perfil local.
const CACHE_NAME = 'tetrisjacp-v13';
const ASSETS_TO_CACHE = [
    './', './manifest.json', './css/style.css', './js/app.js', './js/updates.js',
    './js/audio/SoundEffects.js', './js/models/Square.js', './js/models/Pieza.js',
    './js/models/Piezas.js', './js/models/FabricarPiezas.js', './js/models/TableroJuego.js',
    './js/models/GameRules.js', './js/storage/PuntajeStorage.js', './js/storage/PlayerProfile.js',
    './js/ui/Controller.js', './js/ui/Renderer.js', './js/ui/ProfilePanel.js',
    './icons/icon-192.png', './icons/icon-512.png', './icons/icon-1024.png'
];
self.addEventListener('install', event => {
    event.waitUntil((async () => {
        const cache = await caches.open(CACHE_NAME);
        // Si falla un módulo local, mantener la versión anterior completa.
        await cache.addAll(ASSETS_TO_CACHE);
        await cache.add('https://cdn.tailwindcss.com').catch(() => {});
    })());
});
self.addEventListener('message', event => {
    if (event.data?.type === 'SKIP_WAITING') self.skipWaiting();
});
self.addEventListener('activate', event => {
    event.waitUntil(caches.keys().then(keys => Promise.all(
        keys.filter(key => key.startsWith('tetrisjacp-') && key !== CACHE_NAME).map(key => caches.delete(key))
    )).then(() => self.clients.claim()));
});
self.addEventListener('fetch', event => {
    if (event.request.method !== 'GET' || !event.request.url.startsWith('http')) return;
    const url = new URL(event.request.url);
    if (url.origin === self.location.origin && url.pathname.endsWith('/version.json')) {
        event.respondWith(fetch(event.request, { cache: 'no-store' }));
        return;
    }
    event.respondWith((async () => {
        const cache = await caches.open(CACHE_NAME);
        try {
            const response = await fetch(event.request);
            if (response.ok || response.type === 'opaque') await cache.put(event.request, response.clone());
            return response;
        } catch {
            const cached = await cache.match(event.request);
            return cached || (event.request.mode === 'navigate' ? await cache.match('./') : null) || new Response('Sin conexión', { status: 503 });
        }
    })());
});
