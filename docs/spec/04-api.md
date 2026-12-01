# 04 · API REST

- Base: `/api/v1` · JSON · autenticación `Authorization: Bearer <token>`.
- Las lecturas públicas están en `/api/v1/books` y `/api/v1/categories`.
- **Hasta M4**, la escritura sigue en `POST`, `PUT` y `DELETE` de `/v1/books` y `/v1/categories` (solo `ADMIN`), con los cuerpos descritos abajo. `PUT` de un libro todavía exige `stock` y `DELETE` borra en lugar de deshabilitar.

## Endpoints y permisos
🌐 público · 👤 `CUSTOMER` · 🔑 `ADMIN`

| Método | Ruta | Acceso | Éxito | Errores propios | RF |
|---|---|---|---|---|---|
| POST | `/auth/register` | 🌐 | 201 `User` | 409 | 04 |
| POST | `/auth/login` | 🌐 | 200 `AuthResponse` | 401 | 05 |
| GET | `/books` | 🌐 | 200 `Page<BookSummary>` | | 01, 02 |
| GET | `/books/{id}` | 🌐 | 200 `Book` | 404 | 03 |
| GET | `/categories` | 🌐 | 200 `Category[]` | | 02 |
| GET | `/cart` | 👤 | 200 `Cart` | | 06 |
| POST | `/cart/items` | 👤 | 200 `Cart` | 404, 409 | 06 |
| PUT | `/cart/items/{bookId}` | 👤 | 200 `Cart` | 404, 409 | 06 |
| DELETE | `/cart/items/{bookId}` | 👤 | 200 `Cart` | 404 | 06 |
| POST | `/orders` | 👤 | 201 `Order` | 409 | 07 |
| GET | `/orders` | 👤 | 200 `Page<OrderSummary>` | | 09 |
| GET | `/orders/{id}` | 👤 | 200 `Order` | 404 | 09 |
| POST | `/orders/{id}/pay` | 👤 | 200 `Order` | 404, 409 | 08 |
| POST | `/orders/{id}/cancel` | 👤 | 200 `Order` | 404, 409 | 10 |
| GET | `/admin/books` | 🔑 | 200 `Page<Book>` | | 11 |
| GET | `/admin/books/{id}` | 🔑 | 200 `Book` | 404 | 11 |
| POST | `/admin/books` | 🔑 | 201 `Book` | 409 | 11 |
| PUT | `/admin/books/{id}` | 🔑 | 200 `Book` | 404, 409 | 11 |
| DELETE | `/admin/books/{id}` | 🔑 | 204 | 404 | 11 |
| PATCH | `/admin/books/{id}/stock` | 🔑 | 200 `Book` | 404, 409 | 13 |
| POST | `/admin/categories` | 🔑 | 201 `Category` | 409 | 12 |
| PUT | `/admin/categories/{id}` | 🔑 | 200 `Category` | 404, 409 | 12 |
| DELETE | `/admin/categories/{id}` | 🔑 | 204 | 404, 409 | 12 |
| GET | `/admin/orders` | 🔑 | 200 `Page<OrderSummary>` | | 14 |
| GET | `/admin/orders/{id}` | 🔑 | 200 `Order` | 404 | 14 |
| PATCH | `/admin/orders/{id}/status` | 🔑 | 200 `Order` | 404, 409 | 14 |

| POST | `/chat/sessions` | 🌐 👤 | 201 `ChatSession` | 429, 503 | 16–18 |
| POST | `/chat/sessions/{id}/messages` | 🌐 👤 | 200 `text/event-stream` | 404, 409, 429, 503 | 16–18 |
| DELETE | `/chat/sessions/{id}` | 🌐 👤 | 204 | 404 | 16–18 |

El detalle del chat está en [08](08-chatbot.md#api).

Errores comunes: `400` validación, `401` sin token o token inválido, `403` rol insuficiente.

## Parámetros de listado
| Parámetro | Aplica a | Valores |
|---|---|---|
| `q` | `/books`, `/admin/books` | texto, máx. 100 |
| `categoryId` | `/books`, `/admin/books` | id |
| `enabled` | `/admin/books` | `true`, `false` |
| `status` | `/admin/orders` | estado del pedido |
| `page` | listas | desde 0, por defecto 0 |
| `size` | listas | por defecto 12 en libros y 20 en pedidos; máx. 100 |
| `sort` | libros | `title`, `price`, `createdAt` + `,asc` o `,desc`; por defecto `title,asc` |

## Cuerpos de petición
```jsonc
// POST /auth/register
{ "email": "ana@example.com", "password": "********", "fullName": "Ana Pérez" }
// POST /auth/login
{ "email": "ana@example.com", "password": "********" }
// POST /cart/items
{ "bookId": 1, "quantity": 2 }
// PUT /cart/items/{bookId}
{ "quantity": 3 }
// POST /orders
{ "shippingName": "Ana Pérez", "shippingAddress": "Calle 123", "expectedTotal": 31.00 }
// POST y PUT /admin/books  ("stock" solo se acepta al crear, desde M4;
//                            si PUT omite "enabled", se conserva el valor)
{ "isbn": "9780000000002", "title": "Título", "author": "Autor", "description": "…",
  "price": 15.50, "stock": 10, "coverUrl": "https://…", "categoryId": 1, "enabled": true }
// PATCH /admin/books/{id}/stock
{ "delta": -2 }
// POST y PUT /admin/categories
{ "name": "Novela" }
// PATCH /admin/orders/{id}/status
{ "status": "SHIPPED" }
```

## Respuestas
```jsonc
// User
{ "id": 1, "email": "ana@example.com", "fullName": "Ana Pérez", "role": "CUSTOMER" }
// AuthResponse
{ "accessToken": "…", "tokenType": "Bearer", "expiresIn": 3600, "user": { /* User */ } }
// Category
{ "id": 1, "name": "Novela" }
// BookSummary
{ "id": 1, "title": "Título", "author": "Autor", "price": 15.50,
  "coverUrl": "https://…", "available": true, "category": { "id": 1, "name": "Novela" } }
// Book = BookSummary + { "isbn", "description", "stock", "enabled" }
// Cart
{ "items": [ { "bookId": 1, "title": "Título", "unitPrice": 15.50, "quantity": 2,
               "subtotal": 31.00, "stock": 10, "available": true } ],
  "total": 31.00 }
// OrderSummary  ("customerEmail" solo en /admin)
{ "id": 7, "status": "PENDING", "total": 31.00, "createdAt": "2026-12-01T12:00:00Z" }
// Order = OrderSummary + { "shippingName", "shippingAddress",
//   "items": [ { "bookId", "title", "unitPrice", "quantity", "subtotal" } ] }
// Page<T>
{ "content": [], "page": 0, "size": 12, "totalElements": 0, "totalPages": 0 }
```

## Error
```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Stock insuficiente",
  "instance": "/api/v1/orders",
  "code": "INSUFFICIENT_STOCK",
  "bookId": 1,
  "availableStock": 1
}
```

Códigos: `VALIDATION_ERROR`, `INVALID_CREDENTIALS`, `EMAIL_TAKEN`, `ISBN_TAKEN`, `CATEGORY_NAME_TAKEN`, `CATEGORY_IN_USE`, `NOT_FOUND`, `INSUFFICIENT_STOCK`, `BOOK_UNAVAILABLE`, `EMPTY_CART`, `TOTAL_CHANGED`, `INVALID_STATUS_TRANSITION`, `UNAUTHORIZED`, `FORBIDDEN`, `CONFLICT`, `RATE_LIMITED`, `CHAT_LIMIT_REACHED`, `CHAT_UNAVAILABLE`.
