import test from 'node:test';
import assert from 'node:assert/strict';
import { fallSpeed, LockDelay } from '../js/models/GameRules.js';
import { FabricarPiezas } from '../js/models/FabricarPiezas.js';
import { TableroJuego } from '../js/models/TableroJuego.js';
import { PlayerProfile, dailyMissions } from '../js/storage/PlayerProfile.js';
import { newerVersion } from '../js/updates.js';

test('curva progresiva con mínimo 140 ms', () => {
    assert.equal(fallSpeed(1), 1000);
    assert.equal(fallSpeed(2), 860);
    assert.equal(fallSpeed(6), 470);
    assert.equal(fallSpeed(100), 140);
});
test('gracia de 500 ms y máximo de 12 reinicios', () => {
    const lock = new LockDelay();
    assert.equal(lock.advance(499, true), false);
    lock.move(true, true);
    assert.equal(lock.advance(499, true), false);
    for (let i = 0; i < 11; i++) lock.move(true, true);
    assert.equal(lock.resets, 12);
    lock.advance(499, true);
    lock.move(true, true);
    assert.equal(lock.advance(1, true), true);
    lock.reset();
    assert.equal(lock.resets, 0);
    assert.equal(lock.advance(10000, false), false);
});
test('cada bolsa contiene siete tipos diferentes, aislada por tablero', () => {
    const a = new TableroJuego(), b = new TableroJuego();
    FabricarPiezas.reiniciarBolsa(a);
    FabricarPiezas.reiniciarBolsa(b);
    for (let i = 0; i < 20; i++) {
        const names = new Set();
        for (let j = 0; j < 7; j++) {
            names.add(FabricarPiezas.crearPiezaAleatoria(a).constructor.name);
            FabricarPiezas.crearPiezaAleatoria(b);
        }
        assert.equal(names.size, 7);
    }
});
test('contacto con suelo conserva la pieza; hard drop fija inmediatamente', () => {
    const game = new TableroJuego();
    game.generarNuevaPieza();
    while (game.moverPiezaAbajo()) {}
    const piece = game.piezaActual;
    game.avanzar(499);
    assert.equal(game.piezaActual, piece);
    game.avanzar(1);
    assert.equal(game.piezaActual, null);
    game.generarNuevaPieza();
    game.hardDrop();
    assert.equal(game.piezaActual, null);
});
test('niveles por líneas, combos, B2B y ruptura de rachas', () => {
    const game = new TableroJuego();
    game.actualizarPuntuacion(4);
    assert.equal(game.nivel, 1);
    game.actualizarPuntuacion(4);
    assert.equal(game.combo, 2);
    assert.equal(game.backToBack, true);
    assert.equal(game.puntaje, 4050);
    game.actualizarPuntuacion(0);
    assert.equal(game.combo, 0);
    game.actualizarPuntuacion(2);
    assert.equal(game.nivel, 2);
    assert.equal(game.lineasTotales, 10);
    assert.equal(game.velocidadCaida, 860);
    assert.equal(game.backToBack, false);
    game.actualizarPuntuacion(4);
    assert.equal(game.backToBack, false);
});
test('perfil persiste, misiones recompensan una vez y cambian por fecha local', () => {
    let stored = null;
    const storage = { getItem: () => stored, setItem: (_, value) => { stored = value; } };
    let day = '2026-12-23';
    const profile = new PlayerProfile(storage, () => day);
    const game = { mejorCombo: 5, nivel: 10, lineasTotales: 100, backToBack: true, puntaje: 10000, tetrises: 25 };
    for (let i = 0; i < 25; i++) profile.recordPiece(game, 4);
    const dailyXp = profile.data.xp;
    assert.ok(dailyXp > 0);
    profile.checkRewards();
    assert.equal(profile.data.xp, dailyXp);
    profile.finish(game);
    assert.equal(profile.data.games, 1);
    const restored = new PlayerProfile(storage, () => day);
    assert.equal(restored.data.xp, profile.data.xp);
    assert.ok(restored.data.achievements.includes('gold'));
    assert.equal(restored.selectTheme(3), true);
    day = '2026-12-24';
    restored.ensureDay();
    assert.equal(restored.data.daily.lines, 0);
    assert.deepEqual(restored.data.daily.claimed, []);
    assert.equal(dailyMissions(day).length, 3);
});
test('comparación numérica de versiones', () => {
    assert.ok(newerVersion('v1.10.0', '1.2.0'));
    assert.equal(newerVersion('1.2.0', '1.2.0'), false);
    assert.equal(newerVersion('1.1', '1.2.0'), false);
    assert.equal(newerVersion('basura', '1.2.0'), false);
});
