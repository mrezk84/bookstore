import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { ChatService } from '../core/chat.service';
import { setup, storeSession } from '../core/testing';
import { ChatWidget } from './chat-widget';

const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status });

/** Respuesta SSE entregada en los trozos indicados. */
function stream(...chunks: string[]): Response {
  const encoder = new TextEncoder();
  return new Response(new ReadableStream({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(encoder.encode(chunk)));
      controller.close();
    },
  }));
}

const event = (name: string, data: unknown) => `event:${name}\ndata:${JSON.stringify(data)}\n\n`;
const created = () => json({ id: 'c1', chatToken: 'secreto' }, 201);

describe('chat', () => {
  let fetch: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    sessionStorage.clear();
    fetch = vi.fn();
    vi.stubGlobal('fetch', fetch);
  });

  afterEach(() => vi.unstubAllGlobals());

  const headersOf = (call: number) => fetch.mock.calls[call][1].headers as Record<string, string>;

  function service(): ChatService {
    setup();
    return TestBed.inject(ChatService);
  }

  it('lee eventos cortados en cualquier punto y envía los tokens solo a la API propia', async () => {
    storeSession();
    const answer = event('status', { state: 'searching' }) + event('message', { text: 'Hay un libro' }) + event('done', {});
    fetch.mockResolvedValueOnce(created()).mockResolvedValueOnce(stream(...answer.match(/[\s\S]{1,7}/g)!));
    const chat = service();

    expect(await chat.send('  hola ')).toBe('sent');

    expect(chat.messages()).toEqual([{ from: 'user', text: 'hola' }, { from: 'assistant', text: 'Hay un libro' }]);
    expect(chat.status()).toBe('idle');
    expect(fetch.mock.calls.map(([url]) => url)).toEqual(['/api/v1/chat/sessions', '/api/v1/chat/sessions/c1/messages']);
    expect(headersOf(0)['Authorization']).toBe('Bearer token-1');
    expect(headersOf(1)['X-Chat-Token']).toBe('secreto');
    expect(sessionStorage.getItem('bookstore.session')).not.toContain('secreto');
  });

  it('sin sesión no envía Authorization y reutiliza la conversación', async () => {
    fetch.mockResolvedValueOnce(created())
      .mockResolvedValueOnce(stream(event('done', {})))
      .mockResolvedValueOnce(stream(event('done', {})));
    const chat = service();

    await chat.send('uno');
    await chat.send('dos');

    expect(fetch).toHaveBeenCalledTimes(3);
    expect(headersOf(0)['Authorization']).toBeUndefined();
  });

  it.each([
    ['error previo al stream', json({ code: 'CHAT_LIMIT_REACHED' }, 429), 'CHAT_LIMIT_REACHED'],
    ['evento error', stream(event('error', { code: 'CHAT_UNAVAILABLE' })), 'CHAT_UNAVAILABLE'],
    ['stream cortado', stream(event('status', { state: 'thinking' })), 'CHAT_UNAVAILABLE'],
  ])('informa el fallo: %s', async (_, response, code) => {
    fetch.mockResolvedValueOnce(created()).mockResolvedValueOnce(response);
    const chat = service();

    expect(await chat.send('hola')).toBe('failed');

    expect(chat.error()?.code).toBe(code);
    expect(chat.status()).toBe('idle');
  });

  it('al cambiar de usuario descarta la conversación y la borra con el token anterior', async () => {
    storeSession();
    fetch.mockResolvedValueOnce(created())
      .mockResolvedValueOnce(stream(event('message', { text: 'Tus pedidos' }), event('done', {})))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));
    const chat = service();
    TestBed.tick();
    await chat.send('mis pedidos');

    TestBed.inject(AuthService).logout();
    TestBed.tick();

    expect(chat.messages()).toEqual([]);
    expect(fetch.mock.calls[2][1].method).toBe('DELETE');
    expect(headersOf(2)['Authorization']).toBe('Bearer token-1');
  });

  async function widget() {
    setup([{ path: 'admin', children: [] }]);
    const fixture = TestBed.createComponent(ChatWidget);
    await fixture.whenStable();
    const root = fixture.nativeElement as HTMLElement;
    return { fixture, root };
  }

  it('avisa de la IA, muestra el texto sin interpretar HTML y se cierra con Escape', async () => {
    fetch.mockResolvedValueOnce(created())
      .mockResolvedValueOnce(stream(event('message', { text: '<img src=x onerror=alert(1)>' }), event('done', {})));
    const { fixture, root } = await widget();
    root.querySelector<HTMLButtonElement>('.chat-toggle')!.click();
    await fixture.whenStable();
    expect(root.textContent).toContain('inteligencia artificial');
    expect(root.textContent).toContain('Anthropic');

    await TestBed.inject(ChatService).send('hola');
    await fixture.whenStable();
    expect(root.querySelector('.chat-log img')).toBeNull();
    expect(root.querySelector('.chat-log')!.textContent).toContain('<img src=x');

    root.querySelector('.chat-panel')!.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    await fixture.whenStable();
    expect(root.querySelector('.chat-panel')).toBeNull();
  });

  it.each([
    ['devuelve el texto si falla', false, 'hola'],
    ['no lo devuelve si se descartó la conversación', true, ''],
  ])('al enviar %s', async (_, cancel, draft) => {
    let fail!: (reason: Error) => void;
    fetch.mockReturnValueOnce(new Promise((_resolve, reject) => (fail = reject)));
    const { fixture, root } = await widget();
    root.querySelector<HTMLButtonElement>('.chat-toggle')!.click();
    await fixture.whenStable();
    const input = root.querySelector<HTMLInputElement>('.chat-panel input')!;
    input.value = 'hola';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    root.querySelector<HTMLFormElement>('.chat-panel form')!.dispatchEvent(new Event('submit'));

    if (cancel) {
      TestBed.inject(ChatService).reset();
    }
    fail(new Error('sin red'));
    await new Promise((resolve) => setTimeout(resolve));
    await fixture.whenStable();

    expect(input.value).toBe(draft);
  });

  it('no aparece en la administración', async () => {
    const { fixture, root } = await widget();
    expect(root.querySelector('.chat-toggle')).not.toBeNull();

    await TestBed.inject(Router).navigateByUrl('/admin');
    await fixture.whenStable();

    expect(root.querySelector('.chat-toggle')).toBeNull();
  });
});
