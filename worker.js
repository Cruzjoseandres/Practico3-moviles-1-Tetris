const LATEST_APK_URL = 'https://github.com/Cruzjoseandres/Practico3-moviles-1-Tetris/releases/latest/download/TetrisJACP.apk';

export default {
    async fetch(request, env) {
        const url = new URL(request.url);

        if (url.pathname === '/download/TetrisJACP.apk' || url.pathname === '/TetrisJACP.apk') {
            if (request.method !== 'GET' && request.method !== 'HEAD') {
                return new Response('Method Not Allowed', { status: 405 });
            }

            const upstream = await fetch(LATEST_APK_URL, {
                method: request.method,
                redirect: 'follow',
                headers: {
                    'User-Agent': 'TetrisJACP-Cloudflare-Proxy/1.0'
                }
            });

            if (!upstream.ok) {
                return new Response('No se pudo obtener el APK en este momento.', { status: 502 });
            }

            const headers = new Headers();
            headers.set('Content-Type', 'application/vnd.android.package-archive');
            headers.set('Content-Disposition', 'attachment; filename="TetrisJACP.apk"');
            headers.set('Cache-Control', 'public, max-age=300');
            headers.set('X-Content-Type-Options', 'nosniff');

            const contentLength = upstream.headers.get('Content-Length');
            if (contentLength) {
                headers.set('Content-Length', contentLength);
            }

            return new Response(request.method === 'HEAD' ? null : upstream.body, {
                status: 200,
                headers
            });
        }

        return env.ASSETS.fetch(request);
    }
};
