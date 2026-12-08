import { Component, OnDestroy, OnInit, signal } from '@angular/core';
import { Icon } from '../../shared/icon';
import { MatrixRain } from '../../shared/cyber';

interface Line { text: string; cls: string; }

/** Panneau de présentation des pages d'authentification : pluie Matrix + terminal animé. */
@Component({
  selector: 'cg-auth-hero',
  imports: [Icon, MatrixRain],
  styleUrl: './auth.scss',
  template: `
    <section class="hero">
      <cg-matrix-rain />
      <div class="brand">
        <span class="logo"><cg-icon name="shield-check" [size]="34" [stroke]="1.8" /></span>
        <div>
          <h1>CYBER<span>GUARD</span></h1>
          <small>// THREAT DETECTION ASSISTANT · AI</small>
        </div>
      </div>
      <p class="lead">Détectez, analysez et comprenez les cybermenaces : emails de phishing, URLs malveillantes,
        vulnérabilités CVE et techniques d'attaque MITRE ATT&amp;CK.</p>

      <div class="terminal" aria-hidden="true">
        <header><i></i><i></i><i></i><span>root&#64;cyberguard: ~/threat-intel</span></header>
        <pre>@for (l of shown(); track $index) {<span [class]="l.cls">{{ l.text }}</span>
}<span class="cursor"></span></pre>
      </div>

      <div class="features">
        <div><cg-icon name="mail" />Phishing</div>
        <div><cg-icon name="link" />URLs</div>
        <div><cg-icon name="bug" />CVE / NVD</div>
        <div><cg-icon name="target" />ATT&amp;CK</div>
      </div>
    </section>`
})
export class AuthHero implements OnInit, OnDestroy {
  private readonly lines: Line[] = [
    { text: '$ cyberguard --init --secure', cls: 'cmd' },
    { text: '[ OK ] Chargement des signatures de phishing', cls: 'ok' },
    { text: '[ OK ] Synchronisation NVD : base CVE à jour', cls: 'ok' },
    { text: '[ OK ] Flux PhishTank / OpenPhish connectés', cls: 'ok' },
    { text: '[ OK ] Matrice MITRE ATT&CK : 14 tactiques', cls: 'ok' },
    { text: '[WARN] 3 menaces critiques détectées dans la veille', cls: 'warn' },
    { text: '$ authentification requise…', cls: 'cmd' }
  ];
  protected shown = signal<Line[]>([]);
  private timer: ReturnType<typeof setInterval> | null = null;

  ngOnInit() {
    let i = 0;
    this.timer = setInterval(() => {
      if (i >= this.lines.length) { if (this.timer) clearInterval(this.timer); return; }
      const line = this.lines[i++];
      this.shown.update(s => [...s, line]);
    }, 450);
  }

  ngOnDestroy() {
    if (this.timer) clearInterval(this.timer);
  }
}
