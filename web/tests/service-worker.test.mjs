import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

function worker() {
    const listeners = new Map(), entries = new Map();
    let skips = 0, claims = 0, offline = false;
    const deleted = [], requests = [];
    const cache = {
        async addAll(paths) {
            paths.forEach(path => assert.ok(existsSync(fileURLToPath(new URL(path === './' ? '../index.html' : `../${path}`, import.meta.url))), path));
            entries.set('./', new Response('inicio guardado'));
        },
        async add() {},
        async match(request) { return entries.get(typeof request === 'string' ? request : request.url)?.clone(); },
        async put(request, response) { entries.set(request.url, response.clone()); }
    };
    const sandbox = {
        URL, Response,
        self: { location: { origin: 'https://tetris.test' }, addEventListener: (name, fn) => listeners.set(name, fn), skipWaiting: () => skips++, clients: { claim: async () => claims++ } },
        caches: { open: async () => cache, keys: async () => ['tetrisjacp-v13', 'tetrisjacp-v14', 'tetrisjacp-v15', 'another-app'], delete: async key => deleted.push(key) },
        fetch: async (request, options) => {
            requests.push({ request, options });
            if (offline) throw new Error('offline');
            return new Response('contenido nuevo');
        }
    };
    vm.runInNewContext(readFileSync(new URL('../sw.js', import.meta.url), 'utf8'), sandbox);
    const lifecycle = async name => {
        let pending;
        listeners.get(name)({ waitUntil: promise => { pending = promise; } });
        await pending;
    };
    return {
        listeners, entries, requests, deleted, lifecycle,
        setOffline: () => { offline = true; },
        counts: () => ({ skips, claims }),
        async fetch(path, mode = 'cors') {
            let result;
            listeners.get('fetch')({ request: { method: 'GET', url: `https://tetris.test${path}`, mode }, respondWith: promise => { result = promise; } });
            return result;
        }
    };
}
test('precache completo activa la versión nueva automáticamente sin mensajes ni clics', async () => {
    const sw = worker();
    await sw.lifecycle('install');
    assert.equal(sw.counts().skips, 1);
    await sw.lifecycle('activate');
    assert.deepEqual(sw.deleted, ['tetrisjacp-v13', 'tetrisjacp-v14']);
    assert.equal(sw.counts().claims, 1);
});

test('la caché y la etiqueta pública corresponden a v1.2.3', () => {
    const sw = readFileSync(new URL('../sw.js', import.meta.url), 'utf8');
    const html = readFileSync(new URL('../index.html', import.meta.url), 'utf8');
    const version = JSON.parse(readFileSync(new URL('../version.json', import.meta.url), 'utf8'));
    assert.match(sw, /CACHE_NAME = 'tetrisjacp-v15'/);
    assert.match(html, /Edición Arcade · v1\.2\.3/);
    assert.equal(version.version, '1.2.3');
});

test('la Web elimina la interfaz de actualización y conserva la descarga APK', () => {
    const html = readFileSync(new URL('../index.html', import.meta.url), 'utf8');
    const css = readFileSync(new URL('../css/style.css', import.meta.url), 'utf8');
    const app = readFileSync(new URL('../js/app.js', import.meta.url), 'utf8');
    const serviceWorker = readFileSync(new URL('../sw.js', import.meta.url), 'utf8');
    assert.doesNotMatch(html, /updateBanner|btnActualizar|Nueva versión disponible|Actualizar ahora/);
    assert.doesNotMatch(css, /updateBanner|btnActualizar/);
    assert.doesNotMatch(app, /initUpdates|updates\.js/);
    assert.doesNotMatch(serviceWorker, /updates\.js/);
    assert.equal(existsSync(new URL('../js/updates.js', import.meta.url)), false);
    assert.match(html, /href="\/download\/TetrisJACP\.apk"/);
});
test('version.json siempre usa red sin almacenar una copia obsoleta', async () => {
    const sw = worker();
    await sw.fetch('/version.json?t=42');
    assert.equal(sw.requests[0].options.cache, 'no-store');
    assert.equal(sw.entries.size, 0);
    sw.setOffline();
    await assert.rejects(sw.fetch('/version.json'));
});
test('network-first guarda respuesta nueva y permite jugar sin conexión', async () => {
    const sw = worker();
    await sw.lifecycle('install');
    assert.equal(await (await sw.fetch('/js/app.js')).text(), 'contenido nuevo');
    sw.setOffline();
    assert.equal(await (await sw.fetch('/js/app.js')).text(), 'contenido nuevo');
    assert.equal(await (await sw.fetch('/index.html', 'navigate')).text(), 'inicio guardado');
    assert.equal((await sw.fetch('/missing.js')).status, 503);
});
