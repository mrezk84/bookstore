# 05 · Frontend (Angular)

Angular 22 con componentes standalone, signals, `HttpClient`, formularios reactivos y rutas con carga diferida.

## Rutas
| Ruta | Página | Guard |
|---|---|---|
| `/` | `CatalogPage` | |
| `/books/:id` | `BookDetailPage` | |
| `/login`, `/register` | `LoginPage`, `RegisterPage` | `guestGuard` |
| `/cart` | `CartPage` | `customerGuard` |
| `/checkout` | `CheckoutPage` | `customerGuard` |
| `/orders`, `/orders/:id` | `OrderListPage`, `OrderDetailPage` | `customerGuard` |
| `/admin/books`, `/admin/books/new`, `/admin/books/:id` | `AdminBookListPage`, `AdminBookFormPage` | `adminGuard` |
| `/admin/categories` | `AdminCategoriesPage` | `adminGuard` |
| `/admin/orders`, `/admin/orders/:id` | `AdminOrderListPage`, `AdminOrderDetailPage` | `adminGuard` |
| `**` | `NotFoundPage` | |

## Piezas transversales
| Elemento | Responsabilidad |
|---|---|
| `AuthService` | Login, registro, logout; signals `currentUser`, `isLoggedIn`, `isAdmin`; restaura la sesión y descarta tokens vencidos |
| `authInterceptor` | Agrega `Authorization: Bearer` solo en peticiones a la API propia |
| `errorInterceptor` | Ante 401 (salvo en login) cierra sesión y redirige con `returnUrl`; normaliza `ProblemDetail` |
| `customerGuard`, `adminGuard`, `guestGuard` | `CanActivateFn` que devuelven `UrlTree` al redirigir |
| `CartService` | Signal con el carrito devuelto por el servidor; `itemCount` y `total` derivados; se vacía al cerrar sesión |
| `BookService`, `CategoryService`, `OrderService` | Acceso a la API |

`ChatWidget`: botón flotante disponible en todas las páginas, fuera de `/admin`. Usa `ChatService`, lee la respuesta en streaming con `fetch` (agrega el header `Authorization` por su cuenta, porque no pasa por los interceptores) y muestra el texto sin interpretar HTML. Al iniciar o cerrar sesión descarta la conversación.

`OrderDetailPage` muestra "Pagar" (simulado) y "Cancelar" solo cuando el pedido está `PENDING`. `AdminOrderDetailPage` ofrece únicamente las transiciones válidas del [ciclo de vida](03-modelo-de-datos.md#ciclo-de-vida-del-pedido).

Componentes compartidos: `Header`, `BookCard`, `Pagination`, `StatusBadge`, `EmptyState`, `ErrorMessage`.

## Pantallas principales

```
Catálogo
┌──────────────────────────────────────────────────────┐
│ Librería        [Buscar…]        Carrito(2)  Ana ▾   │
├────────────┬─────────────────────────────────────────┤
│ Categorías │ Orden: [Título ▾]                       │
│ • Todas    │ ┌────────┐ ┌────────┐ ┌────────┐        │
│ • Novela   │ │portada │ │portada │ │portada │        │
│ • Historia │ │título  │ │título  │ │título  │        │
│            │ │precio  │ │precio  │ │Agotado │        │
│            │ └────────┘ └────────┘ └────────┘        │
│            │            ‹ 1 2 3 ›                    │
└────────────┴─────────────────────────────────────────┘

Carrito
┌──────────────────────────────────────────────────────┐
│ Libro            Precio   Cantidad   Subtotal        │
│ Título           15.50    [-] 2 [+]   31.00   Quitar │
│                                      Total:   31.00  │
│                                    [Finalizar compra]│
└──────────────────────────────────────────────────────┘

Checkout
┌──────────────────────────────────────────────────────┐
│ Nombre     [____________]     Resumen                │
│ Dirección  [____________]     2 × Título    31.00    │
│ [Confirmar pedido]            Total         31.00    │
└──────────────────────────────────────────────────────┘
```

## Configuración
`apiUrl` por entorno (`src/environments/`); en desarrollo se usa el proxy de Angular (`/api` → `http://localhost:8080`). Moneda (USD) y locale (`es`) se definen en `app.config.ts`. Estilos en CSS propio.

`ChatWidget` y `ChatService` se añaden en M6.
