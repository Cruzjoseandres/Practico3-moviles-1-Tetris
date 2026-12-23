export const RANKS = ['Bronce', 'Plata', 'Oro', 'Platino', 'Diamante', 'Leyenda'];
const THRESHOLDS = [0, 500, 1500, 3500, 7000, 12000];
export const THEMES = [
    { name: 'Neon Cyber', background: '#0f111a', colors: ['#ff1744', '#00ff88', '#486bff', '#ffe600', '#ed44ff', '#00e5ff', '#ff9800'], rank: 0, achievements: 0 },
    { name: 'Retro GameBoy', background: '#0f380f', colors: ['#9bbc0f', '#8bac0f', '#306230', '#cadc80'], rank: 1, achievements: 3 },
    { name: 'Vaporwave', background: '#24143e', colors: ['#ff71ce', '#01cdfe', '#05ffa1', '#b967ff', '#fffb96'], rank: 2, achievements: 6 },
    { name: 'Matrix', background: '#020e06', colors: ['#00ff41', '#008f11', '#76ff8a', '#38bf55'], rank: 3, achievements: 9 }
];
export const ACHIEVEMENTS = [
    ['tetris', 'Primer Tetris', p => p.tetrises >= 1],
    ['combo3', 'Combo x3', p => p.bestCombo >= 3],
    ['combo5', 'Combo x5', p => p.bestCombo >= 5],
    ['level5', 'Nivel 5', p => p.bestLevel >= 5],
    ['level10', 'Nivel 10', p => p.bestLevel >= 10],
    ['lines40', '40 líneas en una partida', p => p.bestLines >= 40],
    ['lines100', '100 líneas acumuladas', p => p.lines >= 100],
    ['games5', '5 partidas jugadas', p => p.games >= 5],
    ['b2b', 'Tetris consecutivos', p => p.backToBacks >= 1],
    ['gold', 'Rango Oro', p => p.xp >= 1500]
];
export function localDate(date = new Date()) {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}
export function dailyMissions(date) {
    const seed = [...date].reduce((sum, c) => sum + c.charCodeAt(0), 0);
    return [
        { key: 'lines', target: 10 + seed % 3 * 5, label: 'Eliminar líneas', xp: 100 },
        { key: 'tetrises', target: 1 + seed % 2, label: 'Completar Tetris', xp: 120 },
        seed % 2 ? { key: 'level', target: 3, label: 'Alcanzar nivel', xp: 100 } : { key: 'combo', target: 3, label: 'Conseguir combo', xp: 100 }
    ];
}
export class PlayerProfile {
    constructor(storage = globalThis.localStorage, today = localDate) {
        this.storage = storage;
        this.today = today;
        let saved;
        try { saved = JSON.parse(storage.getItem('tetrisjacp-profile-v1')); } catch { /* Perfil nuevo o almacenamiento no disponible. */ }
        this.data = { xp: 0, lines: 0, tetrises: 0, games: 0, bestCombo: 0, bestLevel: 1, bestLines: 0, backToBacks: 0, achievements: [], theme: 0, ...saved };
        this.ensureDay();
    }
    ensureDay() {
        if (this.data.daily?.date !== this.today()) this.data.daily = { date: this.today(), lines: 0, tetrises: 0, level: 1, combo: 0, claimed: [] };
    }
    save() {
        try { this.storage.setItem('tetrisjacp-profile-v1', JSON.stringify(this.data)); } catch { /* La partida funciona también sin almacenamiento. */ }
    }
    get rankIndex() { return THRESHOLDS.reduce((rank, xp, i) => this.data.xp >= xp ? i : rank, 0); }
    get rank() { return RANKS[this.rankIndex]; }
    get xpLevel() { return Math.floor(this.data.xp / 250) + 1; }
    isThemeUnlocked(index) { return index === 0 || this.rankIndex >= THEMES[index].rank || this.data.achievements.length >= THEMES[index].achievements; }
    selectTheme(index) {
        if (!THEMES[index] || !this.isThemeUnlocked(index)) return false;
        this.data.theme = index;
        this.save();
        return true;
    }
    recordPiece(game, lines) {
        this.ensureDay();
        const p = this.data;
        p.lines += lines;
        p.tetrises += lines === 4 ? 1 : 0;
        p.backToBacks += game.backToBack ? 1 : 0;
        p.bestCombo = Math.max(p.bestCombo, game.mejorCombo);
        p.bestLevel = Math.max(p.bestLevel, game.nivel);
        p.bestLines = Math.max(p.bestLines, game.lineasTotales);
        p.daily.lines += lines;
        p.daily.tetrises += lines === 4 ? 1 : 0;
        p.daily.level = Math.max(p.daily.level, game.nivel);
        p.daily.combo = Math.max(p.daily.combo, game.mejorCombo);
        return this.checkRewards();
    }
    finish(game) {
        this.data.games++;
        const xp = Math.floor(game.puntaje / 100) + game.lineasTotales * 10 + (game.nivel - 1) * 30 + game.mejorCombo * 15 + game.tetrises * 60;
        this.data.xp += xp;
        return [`Partida completada: +${xp} XP`, ...this.checkRewards()];
    }
    checkRewards() {
        this.ensureDay();
        const messages = [];
        for (const mission of dailyMissions(this.data.daily.date)) {
            if (this.data.daily[mission.key] >= mission.target && !this.data.daily.claimed.includes(mission.key)) {
                this.data.daily.claimed.push(mission.key);
                this.data.xp += mission.xp;
                messages.push(`Misión completada: ${mission.label} · +${mission.xp} XP`);
            }
        }
        for (const [id, name, condition] of ACHIEVEMENTS) {
            if (!this.data.achievements.includes(id) && condition(this.data)) {
                this.data.achievements.push(id);
                messages.push(`Logro desbloqueado: ${name}`);
            }
        }
        this.save();
        return messages;
    }
}
