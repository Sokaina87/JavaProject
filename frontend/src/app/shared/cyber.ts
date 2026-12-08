import { AfterViewInit, Component, ElementRef, OnDestroy, inject, input, viewChild } from '@angular/core';
import { AuthService } from '../core/auth.service';
import { Icon } from './icon';

/**
 * En-tête de page façon terminal :
 *   root@cyberguard:~/email-analyzer$ _
 *   [icône] TITRE
 *   sous-titre                                   [actions projetées]
 */
@Component({
  selector: 'cg-page-header',
  imports: [Icon],
  template: `
    <div class="page-header">
      <div class="ph-main">
        <div class="prompt">
          <span class="p-user">{{ user() }}&#64;cyberguard</span><span class="p-sep">:</span><span class="p-path">~/{{ path() }}</span><span class="p-sep">$</span>
          <span class="p-cmd">{{ command() }}</span><span class="cursor" aria-hidden="true"></span>
        </div>
        <div class="ph-title">
          <span class="ph-icon"><cg-icon [name]="icon()" [size]="22" /></span>
          <h1>{{ title() }}</h1>
        </div>
        @if (subtitle()) { <p>{{ subtitle() }}</p> }
      </div>
      <div class="row"><ng-content /></div>
    </div>`,
  styles: `
    .ph-main { display: flex; flex-direction: column; gap: 8px; min-width: 0; }
    .prompt { font-family: var(--font-mono); font-size: 0.78rem; color: var(--text-muted); display: flex; align-items: center; flex-wrap: wrap; }
    .p-user { color: var(--accent); }
    .p-path { color: var(--accent-2); }
    .p-sep { color: var(--text-secondary); margin-right: 6px; }
    .p-cmd { color: var(--text-secondary); }
    .cursor { width: 8px; height: 14px; background: var(--accent); margin-left: 4px; animation: blink 1.1s steps(1) infinite; box-shadow: 0 0 8px var(--accent); }
    .ph-title { display: flex; align-items: center; gap: 12px; }
    .ph-icon {
      width: 42px; height: 42px; border-radius: 10px; display: grid; place-items: center; color: var(--accent);
      background: var(--accent-soft); border: 1px solid var(--accent-border); box-shadow: var(--glow-sm);
    }
    h1 { font-family: var(--font-mono); letter-spacing: 0.02em; }
    p { color: var(--text-secondary); }
  `
})
export class PageHeader {
  private auth = inject(AuthService);
  readonly title = input.required<string>();
  readonly subtitle = input('');
  readonly icon = input('terminal');
  readonly path = input('');
  readonly command = input('');
  protected user = () => (this.auth.user()?.role === 'ADMIN' ? 'root' : 'user');
}

/** Pluie de caractères façon « Matrix » (désactivée si l'utilisateur préfère réduire les animations). */
@Component({
  selector: 'cg-matrix-rain',
  template: `<canvas #cv aria-hidden="true"></canvas>`,
  styles: `:host { position: absolute; inset: 0; overflow: hidden; pointer-events: none; } canvas { width: 100%; height: 100%; display: block; opacity: 0.35; }`
})
export class MatrixRain implements AfterViewInit, OnDestroy {
  private cv = viewChild.required<ElementRef<HTMLCanvasElement>>('cv');
  private frame = 0;
  private timer: ReturnType<typeof setInterval> | null = null;
  private onResize = () => this.resize();
  private drops: number[] = [];
  private readonly fontSize = 15;
  private readonly chars = 'アイウエオカキクケコサシスセソタチツテト0123456789ABCDEF<>/{}[]#$%&*+=';

  ngAfterViewInit() {
    this.resize();
    window.addEventListener('resize', this.onResize);
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) { this.draw(); return; }
    this.timer = setInterval(() => this.draw(), 55);
  }

  ngOnDestroy() {
    if (this.timer) clearInterval(this.timer);
    window.removeEventListener('resize', this.onResize);
    cancelAnimationFrame(this.frame);
  }

  private resize() {
    const canvas = this.cv().nativeElement;
    canvas.width = canvas.clientWidth;
    canvas.height = canvas.clientHeight;
    const cols = Math.ceil(canvas.width / this.fontSize);
    this.drops = Array.from({ length: cols }, () => Math.random() * -50);
  }

  private draw() {
    const canvas = this.cv().nativeElement;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = 'rgba(3, 7, 10, 0.12)';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.font = `${this.fontSize}px "JetBrains Mono", monospace`;
    this.drops.forEach((y, i) => {
      const ch = this.chars[Math.floor(Math.random() * this.chars.length)];
      ctx.fillStyle = Math.random() > 0.96 ? '#d9fff0' : '#00ff9c';
      ctx.fillText(ch, i * this.fontSize, y * this.fontSize);
      this.drops[i] = y * this.fontSize > canvas.height && Math.random() > 0.975 ? 0 : y + 1;
    });
  }
}
