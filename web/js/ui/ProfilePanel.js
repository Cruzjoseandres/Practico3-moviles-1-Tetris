import { ACHIEVEMENTS, dailyMissions, THEMES } from '../storage/PlayerProfile.js';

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
        this.render();
    }
    render() {
        this.profile.ensureDay();
        const p = this.profile.data;
        document.getElementById('rangoJugador').textContent = `${this.profile.rank} · Nivel XP ${this.profile.xpLevel} · ${p.xp} XP`;
        document.getElementById('progresoXP').value = p.xp % 250;
        const content = document.getElementById('perfilContenido');
        content.replaceChildren();
        const heading = text => {
            const h = document.createElement('h3'); h.textContent = text; content.append(h);
        };
        heading(`Logros · ${p.achievements.length}/${ACHIEVEMENTS.length}`);
        for (const [id, name] of ACHIEVEMENTS) {
            const row = document.createElement('p');
            row.textContent = `${p.achievements.includes(id) ? '✓' : '○'} ${name}`;
            content.append(row);
        }
        heading(`Misiones · ${p.daily.date}`);
        for (const m of dailyMissions(p.daily.date)) {
            const row = document.createElement('p');
            row.textContent = `${p.daily.claimed.includes(m.key) ? '✓' : '○'} ${m.label}: ${Math.min(p.daily[m.key], m.target)}/${m.target} · ${m.xp} XP`;
            content.append(row);
        }
        heading('Temas');
        THEMES.forEach((theme, index) => {
            const button = document.createElement('button');
            button.className = 'theme-option';
            button.disabled = !this.profile.isThemeUnlocked(index);
            button.textContent = `${index === p.theme ? '✓ ' : ''}${theme.name}${button.disabled ? ` · Rango ${['Bronce', 'Plata', 'Oro', 'Platino'][theme.rank]} o ${theme.achievements} logros` : ''}`;
            button.addEventListener('click', () => {
                this.profile.selectTheme(index); this.onTheme(index); this.render();
            });
            content.append(button);
        });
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
