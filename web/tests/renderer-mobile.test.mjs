import test from 'node:test';
import assert from 'node:assert/strict';
import { Renderer } from '../js/ui/Renderer.js';

test('el tablero llena un canvas móvil ancho con píxeles nítidos y la última pieza visible', () => {
    const fills = [];
    const ctx = {
        setTransform() {}, clearRect() {}, save() {}, restore() {},
        beginPath() {}, moveTo() {}, lineTo() {}, closePath() {},
        stroke() {}, strokeRect() {}, setLineDash() {},
        fillRect(...rect) { fills.push(rect); }, fill() {}
    };
    const canvas = {
        width: 0, height: 0,
        getContext: () => ctx,
        getBoundingClientRect: () => ({ width: 390, height: 600 })
    };
    const originalWindow = globalThis.window;
    globalThis.window = { devicePixelRatio: 2, addEventListener() {} };
    try {
        const renderer = new Renderer(canvas, null);
        assert.equal(canvas.width, 780);
        assert.equal(canvas.height, 1200);
        const board = Array.from({ length: 20 }, () => Array(10).fill(null));
        board[19][9] = { color: '#ff1744' };
        renderer.dibujarTableroPrincipal({
            obtenerTablero: () => board,
            obtenerSombraPieza: () => null,
            obtenerPiezaActual: () => null
        });
        assert.deepEqual(fills[0], [0, 0, 780, 1200]);
        assert.ok(fills.some(([x, y, width, height]) =>
            x >= 9 * 78 && y >= 19 * 60 && x + width <= 780 && y + height <= 1200));
    } finally {
        globalThis.window = originalWindow;
    }
});
