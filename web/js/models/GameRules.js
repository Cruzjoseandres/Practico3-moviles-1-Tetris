export const LOCK_DELAY = 500;
export const MAX_LOCK_RESETS = 12;
export const fallSpeed = level => Math.max(140, Math.round(1000 * 0.86 ** (level - 1)));

export class LockDelay {
    constructor() { this.reset(); }
    reset() { this.elapsed = 0; this.resets = 0; this.started = false; }
    contact() { this.started = true; }
    move(wasGrounded, grounded) {
        if (wasGrounded && this.started && this.resets < MAX_LOCK_RESETS) {
            this.elapsed = 0;
            this.resets++;
        }
        if (grounded) this.contact();
    }
    advance(ms, grounded) {
        if (!grounded) return false;
        this.contact();
        this.elapsed += ms;
        return this.elapsed >= LOCK_DELAY;
    }
}
