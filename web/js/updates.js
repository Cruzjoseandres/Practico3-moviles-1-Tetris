export const APP_VERSION = '1.2.0';
export function newerVersion(remote, local) {
    const parse = value => /^v?\d+\.\d+(\.\d+)?$/.test(value) ? value.replace(/^v/, '').split('.').map(Number) : null;
    const a = parse(remote), b = parse(local);
    if (!a || !b) return false;
    for (let i = 0; i < 3; i++) {
        if ((a[i] || 0) !== (b[i] || 0)) return (a[i] || 0) > (b[i] || 0);
    }
    return false;
}
export function initUpdates(beforeReload) {
    const banner = document.getElementById('updateBanner');
    const button = document.getElementById('btnActualizar');
    let registration, refreshing = false, versionAvailable = false, activating = false;
    const show = () => { banner.hidden = false; };
    if ('serviceWorker' in navigator) {
        navigator.serviceWorker.addEventListener('controllerchange', () => {
            if (refreshing && !activating) {
                activating = true;
                beforeReload();
                location.reload();
            }
        });
        navigator.serviceWorker.register('./sw.js', { updateViaCache: 'none' }).then(reg => {
            registration = reg;
            if (reg.waiting) show();
            reg.addEventListener('updatefound', () => {
                const installing = reg.installing;
                installing?.addEventListener('statechange', () => {
                    if (installing.state === 'installed' && navigator.serviceWorker.controller) show();
                });
            });
        }).catch(() => { /* La versión web sigue disponible sin SW. */ });
    }
    const check = async () => {
        try {
            const response = await fetch(`./version.json?t=${Date.now()}`, { cache: 'no-store' });
            if (!response.ok) return;
            const version = await response.json();
            if (newerVersion(version.version, APP_VERSION)) { versionAvailable = true; show(); }
            await registration?.update();
        } catch { /* Sin conexión: seguir jugando. */ }
    };
    button.addEventListener('click', async () => {
        button.disabled = true;
        refreshing = true;
        if (registration?.waiting) {
            registration.waiting.postMessage({ type: 'SKIP_WAITING' });
        } else {
            await registration?.update().catch(() => {});
            if (registration?.waiting) registration.waiting.postMessage({ type: 'SKIP_WAITING' });
            else if (registration?.installing) {
                const worker = registration.installing;
                worker.addEventListener('statechange', () => {
                    if (worker.state === 'installed') worker.postMessage({ type: 'SKIP_WAITING' });
                });
            } else if (versionAvailable) { beforeReload(); location.reload(); }
            else { button.disabled = false; refreshing = false; }
        }
    });
    window.addEventListener('focus', check);
    document.addEventListener('visibilitychange', () => { if (!document.hidden) check(); });
    check();
}
