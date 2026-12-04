import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';

export interface ChatMessage { from: 'user' | 'assistant'; text: string }
export type ChatStatus = 'idle' | 'thinking' | 'searching';
/** `cancelled`: la conversación se descartó mientras se enviaba. */
export type SendResult = 'sent' | 'failed' | 'cancelled';

export const CHAT_LIMIT = 'CHAT_LIMIT_REACHED';

const ERRORS: Record<string, string> = {
  [CHAT_LIMIT]: 'El asistente llegó a su límite. Puedes intentar con una conversación nueva o más tarde.',
  RATE_LIMITED: 'Enviaste muchos mensajes seguidos. Espera un momento.',
  CONFLICT: 'Todavía se está respondiendo tu mensaje anterior.',
  NOT_FOUND: 'La conversación venció. Vuelve a enviar tu mensaje.',
  UNAUTHORIZED: 'Tu sesión venció. Inicia sesión de nuevo.',
};
const UNAVAILABLE = 'El asistente no está disponible en este momento.';

interface Conversation { id: string; chatToken: string; authorization?: string }

class ChatFailure extends Error {
  constructor(readonly code: string) {
    super(code);
  }
}

/**
 * Conversación con el asistente. Usa `fetch` para leer el streaming, así que no pasa por los
 * interceptores y agrega `Authorization` por su cuenta. Nada se guarda en el navegador.
 */
@Injectable({ providedIn: 'root' })
export class ChatService {
  private readonly auth = inject(AuthService);
  private readonly url = `${environment.apiUrl}/chat/sessions`;
  private conversation: Conversation | null = null;
  private abort = new AbortController();

  private readonly log = signal<ChatMessage[]>([]);
  private readonly state = signal<ChatStatus>('idle');
  private readonly failure = signal<{ code: string; text: string } | null>(null);

  readonly messages = this.log.asReadonly();
  readonly status = this.state.asReadonly();
  readonly error = this.failure.asReadonly();

  constructor() {
    let userId: number | undefined = this.auth.currentUser()?.id;
    effect(() => {
      const next = this.auth.currentUser()?.id;
      if (next !== userId) {
        userId = next;
        untracked(() => this.reset());
      }
    });
  }

  /** Descarta la conversación e intenta borrarla; si no se puede, el backend la borra por inactividad. */
  reset(): void {
    const old = this.conversation;
    this.conversation = null;
    this.abort.abort();
    this.abort = new AbortController();
    this.log.set([]);
    this.state.set('idle');
    this.failure.set(null);
    if (old) {
      void fetch(`${this.url}/${old.id}`, {
        method: 'DELETE',
        headers: headers(old.authorization, old.chatToken),
        keepalive: true,
      }).catch(() => undefined);
    }
  }

  async send(text: string): Promise<SendResult> {
    const message = text.trim();
    if (!message || this.state() !== 'idle') {
      return 'failed';
    }
    const token = this.auth.token();
    const authorization = token ? `Bearer ${token}` : undefined;
    const { signal: abort } = this.abort;
    this.failure.set(null);
    this.state.set('thinking');
    this.log.update((log) => [...log, { from: 'user', text: message }]);
    try {
      const conversation = this.conversation ?? (await this.create(authorization, abort));
      abort.throwIfAborted();
      this.conversation = conversation;
      const response = await fetch(`${this.url}/${conversation.id}/messages`, {
        method: 'POST',
        headers: headers(authorization, conversation.chatToken),
        body: JSON.stringify({ text: message }),
        signal: abort,
      });
      await check(response);
      await this.read(response, abort);
      return 'sent';
    } catch (error) {
      if (abort.aborted) {
        return 'cancelled';
      }
      this.fail(error instanceof ChatFailure ? error.code : 'CHAT_UNAVAILABLE', authorization);
      return 'failed';
    } finally {
      if (!abort.aborted) {
        this.state.set('idle');
      }
    }
  }

  private async create(authorization: string | undefined, abort: AbortSignal): Promise<Conversation> {
    const response = await fetch(this.url, { method: 'POST', headers: headers(authorization), signal: abort });
    await check(response);
    return { ...((await response.json()) as { id: string; chatToken: string }), authorization };
  }

  private async read(response: Response, abort: AbortSignal): Promise<void> {
    const reader = response.body!.pipeThrough(new TextDecoderStream()).getReader();
    let buffer = '';
    for (;;) {
      const { value, done } = await reader.read();
      abort.throwIfAborted();
      if (done) {
        // Se cortó sin `done`
        throw new ChatFailure('CHAT_UNAVAILABLE');
      }
      buffer += value;
      const blocks = buffer.split(/\r?\n\r?\n/);
      buffer = blocks.pop()!;
      for (const block of blocks) {
        const { event, data } = parse(block);
        if (event === 'done') {
          void reader.cancel().catch(() => undefined);
          return;
        }
        if (event === 'error') {
          throw new ChatFailure(String(data['code'] ?? 'CHAT_UNAVAILABLE'));
        }
        if (event === 'status') {
          this.state.set(data['state'] === 'searching' ? 'searching' : 'thinking');
        }
        if (event === 'message') {
          this.log.update((log) => [...log, { from: 'assistant', text: String(data['text']) }]);
        }
      }
    }
  }

  private fail(code: string, authorization: string | undefined): void {
    if (code === 'NOT_FOUND') {
      this.conversation = null;
    }
    // Solo cierra la sesión si el token rechazado sigue siendo el actual
    if (code === 'UNAUTHORIZED' && authorization === `Bearer ${this.auth.token()}`) {
      this.auth.logout();
    }
    this.failure.set({ code, text: ERRORS[code] ?? UNAVAILABLE });
  }
}

function headers(authorization?: string, chatToken?: string): Record<string, string> {
  return {
    Accept: 'text/event-stream, application/problem+json, application/json',
    'Content-Type': 'application/json',
    ...(authorization ? { Authorization: authorization } : {}),
    ...(chatToken ? { 'X-Chat-Token': chatToken } : {}),
  };
}

async function check(response: Response): Promise<void> {
  if (!response.ok) {
    const body = (await response.json().catch(() => ({}))) as { code?: string };
    throw new ChatFailure(body.code ?? (response.status === 401 ? 'UNAUTHORIZED' : 'CHAT_UNAVAILABLE'));
  }
}

function parse(block: string): { event: string; data: Record<string, unknown> } {
  let event = '';
  let data = '';
  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) {
      event = line.slice(6).trim();
    } else if (line.startsWith('data:')) {
      data += line.slice(5);
    }
  }
  return { event, data: data ? (JSON.parse(data) as Record<string, unknown>) : {} };
}
