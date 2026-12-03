import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';
import { Cart } from './models';

/** Refleja el carrito que devuelve el servidor. */
@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly url = `${environment.apiUrl}/cart`;
  private readonly state = signal<Cart | null>(null);

  readonly cart = this.state.asReadonly();
  readonly itemCount = computed(() => this.state()?.items.reduce((sum, i) => sum + i.quantity, 0) ?? 0);
  readonly total = computed(() => this.state()?.total ?? 0);

  constructor() {
    effect(() => {
      const user = this.auth.currentUser();
      untracked(() => {
        this.state.set(null);
        if (user?.role === 'CUSTOMER') {
          // El error se muestra al abrir el carrito
          this.load().subscribe({ error: () => undefined });
        }
      });
    });
  }

  load(): Observable<Cart> {
    return this.keep(this.http.get<Cart>(this.url));
  }

  add(bookId: number, quantity = 1): Observable<Cart> {
    return this.keep(this.http.post<Cart>(`${this.url}/items`, { bookId, quantity }));
  }

  setQuantity(bookId: number, quantity: number): Observable<Cart> {
    return this.keep(this.http.put<Cart>(`${this.url}/items/${bookId}`, { quantity }));
  }

  remove(bookId: number): Observable<Cart> {
    return this.keep(this.http.delete<Cart>(`${this.url}/items/${bookId}`));
  }

  private keep(request: Observable<Cart>): Observable<Cart> {
    const userId = this.auth.currentUser()?.id;
    return request.pipe(
      tap((cart) => {
        // Una respuesta tardía no debe mostrarse a otra sesión
        if (this.auth.currentUser()?.id === userId) {
          this.state.set(cart);
        }
      }),
    );
  }
}
