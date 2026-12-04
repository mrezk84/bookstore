import { Component, ElementRef, effect, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { CHAT_LIMIT, ChatService } from '../core/chat.service';

/** Botón flotante del asistente. Todo el texto se muestra interpolado, nunca como HTML. */
@Component({
  selector: 'app-chat-widget',
  template: `
    @if (!inAdmin()) {
      @if (open()) {
        <section class="chat-panel" role="dialog" aria-labelledby="chat-title" (keydown.escape)="close()">
          <header>
            <h2 id="chat-title">Asistente</h2>
            @if (chat.messages().length) {
              <button type="button" class="link" (click)="chat.reset()">Nueva conversación</button>
            }
            <button type="button" class="link" (click)="close()">Cerrar</button>
          </header>
          <p class="chat-notice">Conversas con una inteligencia artificial. Anthropic procesa tus mensajes.</p>
          <div #log class="chat-log" aria-live="polite">
            @if (!chat.messages().length) {
              <p class="muted">Pregúntame por libros, tus pedidos o cómo comprar.</p>
            }
            @for (message of chat.messages(); track $index) {
              <p class="chat-message" [class.mine]="message.from === 'user'">
                <span class="sr-only">{{ message.from === 'user' ? 'Tú:' : 'Asistente:' }}</span>{{ message.text }}
              </p>
            }
            @switch (chat.status()) {
              @case ('thinking') { <p class="muted">Pensando…</p> }
              @case ('searching') { <p class="muted">Buscando…</p> }
            }
          </div>
          @if (chat.error(); as error) {
            <p class="field-error" role="alert">{{ error.text }}</p>
            @if (error.code === limit) {
              <button type="button" class="secondary" (click)="chat.reset()">Empezar de nuevo</button>
            }
          }
          <form (submit)="$event.preventDefault(); send()">
            <input #input type="text" maxlength="1000" autocomplete="off" aria-label="Tu mensaje"
                   placeholder="Escribe tu pregunta" [value]="draft()" (input)="draft.set(input.value)" />
            <button type="submit" [disabled]="chat.status() !== 'idle' || !draft().trim()">Enviar</button>
          </form>
        </section>
      }
      <button #toggle type="button" class="chat-toggle" [attr.aria-expanded]="open()" (click)="open.set(!open())">
        Ayuda
      </button>
    }
  `,
})
export class ChatWidget {
  protected readonly chat = inject(ChatService);
  protected readonly limit = CHAT_LIMIT;
  protected readonly open = signal(false);
  protected readonly draft = signal('');
  private readonly router = inject(Router);
  private readonly input = viewChild<ElementRef<HTMLInputElement>>('input');
  private readonly toggle = viewChild<ElementRef<HTMLButtonElement>>('toggle');
  private readonly log = viewChild<ElementRef<HTMLElement>>('log');

  protected readonly inAdmin = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      startWith(null),
      map(() => this.router.url.startsWith('/admin')),
    ),
    { requireSync: true },
  );

  constructor() {
    effect(() => this.input()?.nativeElement.focus());
    effect(() => {
      this.chat.messages();
      this.chat.status();
      const log = this.log()?.nativeElement;
      // Después de pintar el mensaje nuevo
      if (log) {
        setTimeout(() => (log.scrollTop = log.scrollHeight));
      }
    });
  }

  protected async send(): Promise<void> {
    const text = this.draft();
    if (this.chat.status() !== 'idle' || !text.trim()) {
      return;
    }
    this.draft.set('');
    // Si falla, se devuelve el texto para reintentar; si se descartó la conversación, no
    if ((await this.chat.send(text)) === 'failed' && !this.draft()) {
      this.draft.set(text);
    }
  }

  protected close(): void {
    this.open.set(false);
    this.toggle()?.nativeElement.focus();
  }
}
