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
        caches: { open: async () => cache, keys: async () => ['tetrisjacp-v10', 'tetrisjacp-v11', 'another-app'], delete: async key => deleted.push(key) },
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
test('precache incluye todos los módulos locales y espera aceptación', async () => {
    const sw = worker();
    await sw.lifecycle('install');
    assert.equal(sw.counts().skips, 0);
    sw.listeners.get('message')({ data: { type: 'SKIP_WAITING' } });
    assert.equal(sw.counts().skips, 1);
    await sw.lifecycle('activate');
    assert.deepEqual(sw.deleted, ['tetrisjacp-v10']);
    assert.equal(sw.counts().claims, 1);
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
