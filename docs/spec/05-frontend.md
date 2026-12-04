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
| `authInterceptor` | Agrega `Authorization: Bearer` solo en peticiones a la API propia; las lecturas públicas de libros y categorías van sin token |
| `errorInterceptor` | Ante 401 (salvo en login, lecturas sin token o respuestas de una sesión anterior) cierra sesión y redirige con `returnUrl`; normaliza `ProblemDetail` |
| `customerGuard`, `adminGuard`, `guestGuard` | `CanActivateFn` que devuelven `UrlTree` al redirigir |
| `CartService` | Signal con el carrito devuelto por el servidor; `itemCount` y `total` derivados; se vacía al cerrar sesión |
| `BookService`, `CategoryService`, `OrderService` | Acceso a la API |

`ChatWidget`: botón flotante disponible en todas las páginas, fuera de `/admin`. Usa `ChatService`, lee la respuesta en streaming con `fetch` (agrega el header `Authorization` por su cuenta, porque no pasa por los interceptores) y muestra el texto sin interpretar HTML. Al iniciar o cerrar sesión descarta la conversación.

`OrderDetailPage` muestra "Pagar" (simulado) y "Cancelar" solo cuando el pedido está `PENDING`. `AdminOrderDetailPage` ofrece únicamente las transiciones válidas del [ciclo de vida](03-modelo-de-datos.md#ciclo-de-vida-del-pedido).

Componentes compartidos: `Header`, `Footer`, `Logo`, `BookCover`, `CategoryShelf`, `BookCard`, `OrderInfo`, `Pagination`, `StatusBadge`, `EmptyState`, `ErrorMessage`.

## Pantallas principales
La tienda se llama **Entretomos**. La dirección visual, los esquemas de cada pantalla y las portadas dibujadas están en [el spec del rediseño](implementacion/m5.5-diseno-tienda.md).

## Configuración
`apiUrl` por entorno (`src/environments/`); en desarrollo se usa el proxy de Angular (`/api` → `http://localhost:8080`). Moneda (USD) y locale (`es`) se definen en `app.config.ts`. Estilos en CSS propio (`src/styles.css`) y tipografías con `@fontsource`.

`ChatService` guarda el `chatToken` solo en memoria.
