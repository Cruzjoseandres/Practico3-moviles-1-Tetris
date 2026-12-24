import { THEMES } from '../storage/PlayerProfile.js';

/**
 * Renderizador de Canvas para el tablero principal y la siguiente pieza
 * Replica y mejora el dibujado de TableroTetris.kt y SiguientePiezaView.kt
 */
export class Renderer {
    constructor(canvasTablero, canvasSiguiente, canvasSiguienteDesk = null) {
        this.canvasTablero = canvasTablero;
        this.ctxTablero = canvasTablero.getContext('2d');

        this.canvasSiguiente = canvasSiguiente;
        this.ctxSiguiente = canvasSiguiente ? canvasSiguiente.getContext('2d') : null;

        this.canvasSiguienteDesk = canvasSiguienteDesk;
        this.ctxSiguienteDesk = canvasSiguienteDesk ? canvasSiguienteDesk.getContext('2d') : null;

        this.anchoTablero = 10;
        this.altoTablero = 20;

        this.ajustarResolucion();
        window.addEventListener('resize', () => {
            this.ajustarResolucion();
            if (this.lastBoard) this.renderizar(this.lastBoard);
        });
    }

    ajustarResolucion() {
        const dpr = window.devicePixelRatio || 1;

        // Canvas tablero principal
        if (this.canvasTablero) {
            const rect = this.canvasTablero.getBoundingClientRect();
            if (rect.width > 0 && rect.height > 0) {
                this.canvasTablero.width = Math.round(rect.width * dpr);
                this.canvasTablero.height = Math.round(rect.height * dpr);
                this.ctxTablero.setTransform(1, 0, 0, 1, 0, 0);
                this.boardDpr = dpr;
                this.boardReady = true;
            }
        }

        // Canvas siguiente móvil
        if (this.canvasSiguiente) {
            const rectSig = this.canvasSiguiente.getBoundingClientRect();
            if (rectSig.width > 0 && rectSig.height > 0) {
                this.canvasSiguiente.width = rectSig.width * dpr;
                this.canvasSiguiente.height = rectSig.height * dpr;
                this.ctxSiguiente.setTransform(1, 0, 0, 1, 0, 0);
                this.ctxSiguiente.scale(dpr, dpr);
                this.anchoSigPx = rectSig.width;
                this.altoSigPx = rectSig.height;
            }
        }

        // Canvas siguiente desktop
        if (this.canvasSiguienteDesk) {
            const rectDesk = this.canvasSiguienteDesk.getBoundingClientRect();
            if (rectDesk.width > 0 && rectDesk.height > 0) {
                this.canvasSiguienteDesk.width = rectDesk.width * dpr;
                this.canvasSiguienteDesk.height = rectDesk.height * dpr;
                this.ctxSiguienteDesk.setTransform(1, 0, 0, 1, 0, 0);
                this.ctxSiguienteDesk.scale(dpr, dpr);
                this.anchoSigDeskPx = rectDesk.width;
                this.altoSigDeskPx = rectDesk.height;
            }
        }
    }

    setTheme(index) { this.theme = THEMES[index] || THEMES[0]; }

    themeColor(color) {
        const colors = this.theme?.colors || THEMES[0].colors;
        const hash = [...color].reduce((sum, c) => sum + c.charCodeAt(0), 0);
        return colors[hash % colors.length];
    }

    mostrarFeedback(messages) {
        if (!messages.length) return;
        this.feedbackElement?.remove();
        const el = document.createElement('div');
        this.feedbackElement = el;
        el.className = 'board-feedback';
        el.textContent = messages.join('\n');
        this.canvasTablero.parentElement.append(el);
        requestAnimationFrame(() => el.classList.add('visible'));
        setTimeout(() => el.classList.add('salida'), 1100);
        setTimeout(() => el.remove(), 1400);
    }

    renderizar(tableroJuego) {
        this.lastBoard = tableroJuego;
        if (!this.boardReady) {
            this.ajustarResolucion();
        }

        this.dibujarTableroPrincipal(tableroJuego);

        const sigPieza = tableroJuego.obtenerSiguientePieza();
        if (this.ctxSiguiente && this.canvasSiguiente) {
            this._dibujarPiezaEnCanvas(this.ctxSiguiente, this.canvasSiguiente, this.anchoSigPx, this.altoSigPx, sigPieza);
        }
        if (this.ctxSiguienteDesk && this.canvasSiguienteDesk) {
            this._dibujarPiezaEnCanvas(this.ctxSiguienteDesk, this.canvasSiguienteDesk, this.anchoSigDeskPx, this.altoSigDeskPx, sigPieza);
        }
    }

    dibujarTableroPrincipal(tableroJuego) {
        const ctx = this.ctxTablero;
        const w = this.canvasTablero.width;
        const h = this.canvasTablero.height;
        if (!w || !h) return;

        ctx.clearRect(0, 0, w, h);

        const cellW = w / this.anchoTablero;
        const cellH = h / this.altoTablero;
        const dpr = this.boardDpr || 1;

        ctx.save();

        // 1. Dibujar fondo de cuadrícula
        ctx.fillStyle = this.theme?.background || THEMES[0].background;
        ctx.fillRect(0, 0, w, h);

        // Cuadrícula sutil
        ctx.strokeStyle = 'rgba(255, 255, 255, 0.05)';
        ctx.lineWidth = dpr;
        for (let x = 0; x <= this.anchoTablero; x++) {
            ctx.beginPath();
            ctx.moveTo(x * cellW, 0);
            ctx.lineTo(x * cellW, h);
            ctx.stroke();
        }
        for (let y = 0; y <= this.altoTablero; y++) {
            ctx.beginPath();
            ctx.moveTo(0, y * cellH);
            ctx.lineTo(w, y * cellH);
            ctx.stroke();
        }

        // 2. Dibujar bloques fijados en el tablero
        const matriz = tableroJuego.obtenerTablero();
        for (let y = 0; y < this.altoTablero; y++) {
            for (let x = 0; x < this.anchoTablero; x++) {
                const celda = matriz[y][x];
                if (celda) {
                    this.dibujarBloque(ctx, x * cellW, y * cellH, cellW, celda.color, cellH, dpr);
                }
            }
        }

        // 3. Dibujar sombra / pieza fantasma (obtenerSombraPieza)
        const sombra = tableroJuego.obtenerSombraPieza();
        if (sombra) {
            for (const cuadrado of sombra) {
                this.dibujarBloqueFantasma(
                    ctx,
                    cuadrado.x * cellW,
                    cuadrado.y * cellH,
                    cellW,
                    cuadrado.color,
                    cellH,
                    dpr
                );
            }
        }

        // 4. Dibujar pieza activa
        const piezaActiva = tableroJuego.obtenerPiezaActual();
        if (piezaActiva) {
            for (const cuadrado of piezaActiva.obtenerCuadrados()) {
                this.dibujarBloque(
                    ctx,
                    cuadrado.x * cellW,
                    cuadrado.y * cellH,
                    cellW,
                    cuadrado.color,
                    cellH,
                    dpr
                );
            }
        }

        // Borde exterior del tablero neón
        ctx.strokeStyle = 'rgba(0, 229, 255, 0.4)';
        ctx.lineWidth = 2 * dpr;
        ctx.strokeRect(dpr, dpr, w - 2 * dpr, h - 2 * dpr);

        ctx.restore();
    }

    dibujarSiguientePieza(pieza) {
        if (this.ctxSiguiente && this.canvasSiguiente) {
            this._dibujarPiezaEnCanvas(this.ctxSiguiente, this.canvasSiguiente, this.anchoSigPx, this.altoSigPx, pieza);
        }
        if (this.ctxSiguienteDesk && this.canvasSiguienteDesk) {
            this._dibujarPiezaEnCanvas(this.ctxSiguienteDesk, this.canvasSiguienteDesk, this.anchoSigDeskPx, this.altoSigDeskPx, pieza);
        }
    }

    _dibujarPiezaEnCanvas(ctx, canvas, wPx, hPx, pieza) {
        const w = wPx || canvas.clientWidth || 44;
        const h = hPx || canvas.clientHeight || 44;

        ctx.clearRect(0, 0, w, h);

        if (!pieza) return;

        const cuadrados = pieza.obtenerCuadrados();
        if (!cuadrados || cuadrados.length === 0) return;

        let minX = Infinity, maxX = -Infinity;
        let minY = Infinity, maxY = -Infinity;

        for (const c of cuadrados) {
            if (c.x < minX) minX = c.x;
            if (c.x + 1 > maxX) maxX = c.x + 1;
            if (c.y < minY) minY = c.y;
            if (c.y + 1 > maxY) maxY = c.y + 1;
        }

        const piezaAncho = maxX - minX;
        const piezaAlto = maxY - minY;

        const cellSize = Math.min((w * 0.75) / piezaAncho, (h * 0.75) / piezaAlto);
        const totalW = piezaAncho * cellSize;
        const totalH = piezaAlto * cellSize;

        const startX = (w - totalW) / 2;
        const startY = (h - totalH) / 2;

        ctx.save();
        ctx.translate(startX, startY);

        for (const c of cuadrados) {
            const px = (c.x - minX) * cellSize;
            const py = (c.y - minY) * cellSize;
            this.dibujarBloque(ctx, px, py, cellSize, c.color);
        }

        ctx.restore();
    }

    dibujarBloque(ctx, x, y, width, color, height = width, dpr = 1) {
        color = this.themeColor(color);
        const padding = Math.min(dpr, width / 8, height / 8);
        const bx = x + padding;
        const by = y + padding;
        const bWidth = width - padding * 2;
        const bHeight = height - padding * 2;
        const bevel = Math.min(3 * dpr, bWidth / 4, bHeight / 4);

        // Relleno principal
        ctx.fillStyle = color;
        ctx.fillRect(bx, by, bWidth, bHeight);

        // Brillo superior e izquierdo estilo cristal/arcade
        ctx.fillStyle = 'rgba(255, 255, 255, 0.35)';
        ctx.beginPath();
        ctx.moveTo(bx, by);
        ctx.lineTo(bx + bWidth, by);
        ctx.lineTo(bx + bWidth - bevel, by + bevel);
        ctx.lineTo(bx + bevel, by + bevel);
        ctx.lineTo(bx + bevel, by + bHeight - bevel);
        ctx.lineTo(bx, by + bHeight);
        ctx.closePath();
        ctx.fill();

        // Sombra inferior y derecha
        ctx.fillStyle = 'rgba(0, 0, 0, 0.4)';
        ctx.beginPath();
        ctx.moveTo(bx + bWidth, by);
        ctx.lineTo(bx + bWidth, by + bHeight);
        ctx.lineTo(bx, by + bHeight);
        ctx.lineTo(bx + bevel, by + bHeight - bevel);
        ctx.lineTo(bx + bWidth - bevel, by + bHeight - bevel);
        ctx.lineTo(bx + bWidth - bevel, by + bevel);
        ctx.closePath();
        ctx.fill();

        // Borde negro exterior de la celda
        ctx.strokeStyle = '#050508';
        ctx.lineWidth = 1.5 * dpr;
        ctx.strokeRect(bx, by, bWidth, bHeight);
    }

    dibujarBloqueFantasma(ctx, x, y, width, color, height = width, dpr = 1) {
        color = this.themeColor(color);
        const padding = Math.min(dpr, width / 8, height / 8);
        const bx = x + padding;
        const by = y + padding;
        const bWidth = width - padding * 2;
        const bHeight = height - padding * 2;

        // Convertir color a RGBA semitransparente
        ctx.fillStyle = this._convertirColorConOpacidad(color, 0.25);
        ctx.fillRect(bx, by, bWidth, bHeight);

        ctx.strokeStyle = this._convertirColorConOpacidad(color, 0.85);
        ctx.lineWidth = 2 * dpr;
        ctx.setLineDash([3 * dpr, 2 * dpr]);
        ctx.strokeRect(bx, by, bWidth, bHeight);
        ctx.setLineDash([]);
    }

    _convertirColorConOpacidad(color, alpha) {
        if (/^#[0-9a-f]{6}$/i.test(color)) {
            return `rgba(${parseInt(color.slice(1, 3), 16)}, ${parseInt(color.slice(3, 5), 16)}, ${parseInt(color.slice(5, 7), 16)}, ${alpha})`;
        }
        if (color.startsWith('rgb(')) {
            return color.replace('rgb(', 'rgba(').replace(')', `, ${alpha})`);
        }
        return color;
    }
}
