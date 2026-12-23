import { ACHIEVEMENTS, dailyMissions, THEMES } from '../storage/PlayerProfile.js';

const RANK_LABELS = ['Bronce', 'Plata', 'Oro', 'Platino'];

export class ProfilePanel {
    constructor(profile, onTheme) {
        this.profile = profile;
        this.onTheme = onTheme;
        this.dialog = document.getElementById('perfilDialog');
        document.getElementById('btnPerfil').addEventListener('click', () => {
            this.render();
            this.dialog.showModal();
        });
        document.getElementById('cerrarPerfil').addEventListener('click', () => this.dialog.close());
        this.dialog.addEventListener('click', (e) => {
            if (e.target === this.dialog) this.dialog.close();
        });
        this.render();
    }

    render() {
        this.profile.ensureDay();
        const p = this.profile.data;
        const summary = `${this.profile.rank} · Nivel XP ${this.profile.xpLevel} · ${p.xp} XP`;
        document.getElementById('rangoJugador').textContent = summary;
        document.getElementById('progresoXP').value = p.xp % 250;
        const sub = document.getElementById('perfilSubtitulo');
        if (sub) sub.textContent = summary;

        const content = document.getElementById('perfilContenido');
        content.replaceChildren();

        const sectionTitle = (title, meta) => {
            const h = document.createElement('h3');
            h.className = 'profile-section-title';
            const left = document.createElement('span');
            left.textContent = title;
            const right = document.createElement('span');
            right.className = 'text-slate-400 font-normal tracking-normal normal-case';
            right.textContent = meta;
            h.append(left, right);
            content.append(h);
        };

        // 1. Misiones diarias
        sectionTitle('Misiones Diarias', p.daily.date);
        const missionList = document.createElement('div');
        missionList.className = 'mission-list';
        for (const m of dailyMissions(p.daily.date)) {
            const current = Math.min(p.daily[m.key], m.target);
            const done = p.daily.claimed.includes(m.key);
            const pct = Math.round((current / m.target) * 100);

            const card = document.createElement('div');
            card.className = `mission-card${done ? ' done' : ''}`;

            const top = document.createElement('div');
            top.className = 'flex items-center justify-between gap-2 text-xs';
            const label = document.createElement('span');
            label.className = done ? 'text-emerald-300 font-semibold' : 'text-slate-100 font-medium';
            label.textContent = `${done ? '✓ ' : ''}${m.label}`;
            const badge = document.createElement('span');
            badge.className = 'text-[0.7rem] font-semibold text-cyan-300 tabular-nums shrink-0';
            badge.textContent = `${current}/${m.target} · +${m.xp} XP`;
            top.append(label, badge);

            const track = document.createElement('div');
            track.className = 'mission-bar-track';
            const fill = document.createElement('div');
            fill.className = 'mission-bar-fill';
            fill.style.width = `${pct}%`;
            track.append(fill);

            card.append(top, track);
            missionList.append(card);
        }
        content.append(missionList);

        // 2. Temas visuales
        sectionTitle('Temas del Tablero', `${THEMES[p.theme]?.name || 'Neon Cyber'}`);
        const themeGrid = document.createElement('div');
        themeGrid.className = 'theme-grid';
        THEMES.forEach((theme, index) => {
            const unlocked = this.profile.isThemeUnlocked(index);
            const active = index === p.theme;
            const button = document.createElement('button');
            button.type = 'button';
            button.className = `theme-option${active ? ' active' : ''}`;
            button.disabled = !unlocked;

            const top = document.createElement('div');
            top.className = 'flex items-center justify-between gap-2 w-full';
            const name = document.createElement('span');
            name.className = 'text-xs font-semibold text-white';
            name.textContent = theme.name;
            const status = document.createElement('span');
            status.className = active
                ? 'text-[0.65rem] font-bold text-cyan-300 uppercase'
                : 'text-[0.65rem] text-slate-400';
            status.textContent = active ? 'Activo' : (unlocked ? 'Usar' : 'Bloqueado');
            top.append(name, status);

            const swatches = document.createElement('div');
            swatches.className = 'theme-swatches';
            (theme.palette || [theme.bg, theme.accent]).slice(0, 5).forEach((color) => {
                const dot = document.createElement('span');
                dot.className = 'theme-swatch-dot';
                dot.style.background = color;
                swatches.append(dot);
            });

            button.append(top, swatches);

            if (!unlocked) {
                const req = document.createElement('span');
                req.className = 'text-[0.65rem] text-slate-400';
                req.textContent = `Rango ${RANK_LABELS[theme.rank]} o ${theme.achievements} logros`;
                button.append(req);
            }

            button.addEventListener('click', () => {
                this.profile.selectTheme(index);
                this.onTheme(index);
                this.render();
            });
            themeGrid.append(button);
        });
        content.append(themeGrid);

        // 3. Logros
        sectionTitle('Logros', `${p.achievements.length}/${ACHIEVEMENTS.length}`);
        const achGrid = document.createElement('div');
        achGrid.className = 'achievement-grid';
        for (const [id, name] of ACHIEVEMENTS) {
            const unlocked = p.achievements.includes(id);
            const item = document.createElement('div');
            item.className = `achievement-item${unlocked ? ' unlocked' : ''}`;

            const dot = document.createElement('span');
            dot.className = 'achievement-dot';
            dot.textContent = unlocked ? '✓' : '·';

            const label = document.createElement('span');
            label.textContent = name;

            item.append(dot, label);
            achGrid.append(item);
        }
        content.append(achGrid);
    }
}

const toastQueue = [];
let displaying = false;
export function toast(message) {
    toastQueue.push(message);
    if (displaying) return;
    const next = () => {
        if (!toastQueue.length) { displaying = false; return; }
        displaying = true;
        const el = document.createElement('div');
        el.className = 'achievement-toast';
        el.textContent = toastQueue.shift();
        document.getElementById('notificaciones').append(el);
        requestAnimationFrame(() => el.classList.add('visible'));
        setTimeout(() => {
            el.classList.remove('visible');
            setTimeout(() => { el.remove(); next(); }, 250);
        }, 2800);
    };
    next();
}
