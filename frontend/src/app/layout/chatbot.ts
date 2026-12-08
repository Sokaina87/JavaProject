import { Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { ChatMessage, ChatStatus } from '../core/models';
import { ChatFormatPipe } from '../shared/ui';
import { Icon } from '../shared/icon';

/** Chatbot de cybersécurité flottant, disponible sur toutes les pages. */
@Component({
  selector: 'cg-chatbot',
  imports: [FormsModule, ChatFormatPipe, Icon],
  template: `
    @if (open()) {
      <section class="chat" aria-label="Assistant CyberGuard">
        <header>
          <div class="dots" aria-hidden="true"><i></i><i></i><i></i></div>
          <div class="title"><cg-icon name="bot" [size]="16" /> cyberguard-assistant<span class="muted">:~$</span></div>
          @if (status(); as st) {
            <span class="engine" [class.gemini]="st.engine === 'gemini'" [title]="st.engine === 'gemini' ? 'Réponses générées par Google Gemini (' + st.model + '), enrichies par les données CyberGuard' : 'Moteur local à base de règles (aucune clé Gemini configurée)'">
              <cg-icon [name]="st.engine === 'gemini' ? 'sparkles' : 'cpu'" [size]="12" />{{ st.engine === 'gemini' ? 'gemini' : 'local' }}
            </span>
          }
          <button class="close" type="button" (click)="reset()" aria-label="Nouvelle conversation" title="Nouvelle conversation"><cg-icon name="rotate-ccw" [size]="15" /></button>
          <button class="close" type="button" (click)="open.set(false)" aria-label="Fermer"><cg-icon name="x" [size]="16" /></button>
        </header>
        <div class="messages" #scroller>
          <div class="boot">[ OK ] Base CVE chargée · [ OK ] MITRE ATT&amp;CK chargé ·
            @if (status()?.engine === 'gemini') { [ OK ] Google Gemini connecté ({{ status()?.model }}) } @else { [ OK ] Moteur local prêt }
          </div>
          @for (m of messages(); track $index) {
            <div class="msg" [class.user]="m.from === 'user'">
              <span class="who">{{ m.from === 'user' ? 'vous' : 'cyberguard' }} &gt;
                @if (m.engine === 'gemini') { <span class="tag"><cg-icon name="sparkles" [size]="10" />gemini</span> }
              </span>
              <div class="bubble" [innerHTML]="m.text | chatFormat"></div>
              @if (m.suggestions?.length && $last) {
                <div class="suggestions">
                  @for (s of m.suggestions; track s) {
                    <button class="chip" type="button" (click)="send(s)">{{ s }}</button>
                  }
                </div>
              }
            </div>
          }
          @if (loading()) { <div class="msg"><span class="who">cyberguard &gt;</span><div class="bubble typing"><i></i><i></i><i></i></div></div> }
        </div>
        <form (ngSubmit)="send(input)">
          <span class="ps1">$</span>
          <input name="q" [(ngModel)]="input" placeholder="posez votre question…" autocomplete="off" maxlength="2000">
          <button class="btn sm icon-only" type="submit" [disabled]="!input.trim() || loading()" aria-label="Envoyer"><cg-icon name="send" [size]="16" /></button>
        </form>
      </section>
    }
    <button class="fab" type="button" (click)="open.set(!open())" [attr.aria-label]="open() ? 'Fermer l’assistant' : 'Ouvrir l’assistant'">
      <cg-icon [name]="open() ? 'x' : 'bot'" [size]="26" />
    </button>`,
  styles: `
    .fab {
      position: fixed; right: 24px; bottom: 24px; width: 58px; height: 58px; border-radius: 14px;
      border: 1px solid var(--accent); background: var(--surface-1); color: var(--accent); cursor: pointer;
      display: grid; place-items: center; box-shadow: var(--glow); z-index: 60; animation: pulse-glow 3s ease-in-out infinite;
    }
    .fab:hover { background: var(--accent); color: var(--accent-ink); }
    .chat {
      position: fixed; right: 24px; bottom: 96px; width: min(420px, calc(100vw - 32px)); height: min(580px, calc(100vh - 130px));
      z-index: 60; display: flex; flex-direction: column; overflow: hidden;
      background: color-mix(in srgb, var(--bg) 92%, transparent); backdrop-filter: blur(10px);
      border: 1px solid var(--accent-border); border-radius: 12px; box-shadow: var(--shadow), var(--glow-sm);
      animation: fade-up .2s ease;
    }
    header { display: flex; align-items: center; gap: 12px; padding: 10px 12px; background: var(--surface-2); border-bottom: 1px solid var(--border); }
    .dots { display: flex; gap: 6px; }
    .dots i { width: 10px; height: 10px; border-radius: 50%; background: #ff5f57; }
    .dots i:nth-child(2) { background: #febc2e; }
    .dots i:nth-child(3) { background: #28c840; }
    .title { flex: 1; display: flex; align-items: center; gap: 8px; font-family: var(--font-mono); font-size: 0.8rem; color: var(--accent); }
    .close { background: none; border: none; color: var(--text-secondary); cursor: pointer; display: grid; place-items: center; padding: 4px; border-radius: 6px; }
    .close:hover { color: var(--danger); background: rgba(255, 59, 92, 0.1); }
    .messages { flex: 1; overflow-y: auto; display: flex; flex-direction: column; gap: 14px; padding: 14px; }
    .boot { font-family: var(--font-mono); font-size: 0.68rem; color: var(--text-muted); border-bottom: 1px dashed var(--border); padding-bottom: 10px; }
    .msg { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; }
    .msg.user { align-items: flex-end; }
    .who { font-family: var(--font-mono); font-size: 0.68rem; color: var(--accent); text-transform: uppercase; letter-spacing: 0.08em; }
    .msg.user .who { color: var(--accent-2); }
    .bubble { background: var(--surface-1); border: 1px solid var(--border); border-left: 2px solid var(--accent); padding: 10px 12px; border-radius: 4px 10px 10px 10px; max-width: 94%; font-size: 0.86rem; overflow-wrap: anywhere; }
    .msg.user .bubble { border-left: 1px solid var(--border); border-right: 2px solid var(--accent-2); border-radius: 10px 4px 10px 10px; background: rgba(0, 229, 255, 0.06); }
    .bubble :is(strong) { color: var(--accent); }
    .bubble ::ng-deep .li { display: block; padding-left: 4px; margin: 2px 0; }
    .bubble ::ng-deep code { font-family: var(--font-mono); font-size: 0.8rem; color: var(--accent-2); background: var(--surface-3); padding: 1px 5px; border-radius: 4px; }
    .engine { display: inline-flex; align-items: center; gap: 4px; font-family: var(--font-mono); font-size: 0.65rem; text-transform: uppercase; letter-spacing: 0.08em; padding: 2px 7px; border-radius: 10px; color: var(--text-secondary); border: 1px solid var(--border-strong); }
    .engine.gemini { color: var(--accent-2); border-color: rgba(0, 229, 255, 0.45); background: rgba(0, 229, 255, 0.08); box-shadow: 0 0 10px rgba(0, 229, 255, 0.2); }
    .who .tag { display: inline-flex; align-items: center; gap: 3px; margin-left: 6px; color: var(--accent-2); opacity: .8; }
    .typing { display: flex; gap: 5px; padding: 12px 14px; }
    .typing i { width: 6px; height: 6px; border-radius: 50%; background: var(--accent); animation: blink 1s infinite; }
    .typing i:nth-child(2) { animation-delay: .2s; } .typing i:nth-child(3) { animation-delay: .4s; }
    .suggestions { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px; }
    form { display: flex; align-items: center; gap: 8px; padding: 10px 12px; border-top: 1px solid var(--border); background: var(--surface-2); }
    .ps1 { font-family: var(--font-mono); color: var(--accent); font-weight: 700; }
    form input { flex: 1; background: transparent; border: none; box-shadow: none; padding: 6px 2px; font-family: var(--font-mono); font-size: 0.85rem; }
    form input:focus { box-shadow: none; }
  `
})
export class Chatbot implements OnInit {
  private api = inject(ApiService);
  protected status = signal<ChatStatus | null>(null);
  private static readonly GREETING: ChatMessage = {
    from: 'bot',
    text: 'Bonjour ! Je suis l\'assistant **CyberGuard AI**. Posez-moi une question sur une menace, une CVE ou une technique d\'attaque, ou demandez-moi par quoi commencer.',
    suggestions: ['Que dois-je faire en priorité ?', 'Comment reconnaître un email de phishing ?', 'Explique CVE-2021-44228']
  };
  private scroller = viewChild<ElementRef<HTMLDivElement>>('scroller');

  protected open = signal(false);
  protected loading = signal(false);
  protected input = '';
  protected messages = signal<ChatMessage[]>([Chatbot.GREETING]);

  ngOnInit() {
    this.api.chatStatus().subscribe({ next: s => this.status.set(s), error: () => this.status.set(null) });
  }

  reset() {
    this.messages.set([Chatbot.GREETING]);
  }

  send(text: string) {
    const q = text.trim();
    if (!q || this.loading()) return;
    this.input = '';
    // Historique envoyé à Gemini : 10 derniers tours, sans le message d'accueil
    const history = this.messages().slice(1).slice(-10)
      .map(m => ({ role: m.from === 'user' ? 'user' as const : 'model' as const, text: m.text }));
    this.messages.update(m => [...m, { from: 'user', text: q }]);
    this.loading.set(true);
    this.scrollDown();
    this.api.chat(q, history).subscribe({
      next: r => this.push({ from: 'bot', text: r.reply, suggestions: r.suggestions, engine: r.engine }),
      error: () => this.push({ from: 'bot', text: 'Désolé, je ne parviens pas à joindre le serveur.' })
    });
  }

  private push(m: ChatMessage) {
    this.loading.set(false);
    this.messages.update(list => [...list, m]);
    this.scrollDown();
  }

  private scrollDown() {
    setTimeout(() => {
      const el = this.scroller()?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
