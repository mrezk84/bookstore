# 03 · Modelo de datos

```mermaid
erDiagram
    USERS ||--o| CARTS : tiene
    USERS ||--o{ ORDERS : realiza
    USERS |o--o{ CHAT_SESSIONS : conversa
    CATEGORIES ||--o{ BOOKS : agrupa
    CARTS ||--o{ CART_ITEMS : contiene
    BOOKS ||--o{ CART_ITEMS : referencia
    ORDERS ||--|{ ORDER_ITEMS : contiene
    BOOKS ||--o{ ORDER_ITEMS : referencia

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar role
        timestamptz created_at
    }
    CATEGORIES {
        bigint id PK
        varchar name UK
    }
    BOOKS {
        bigint id PK
        varchar isbn UK
        varchar title
        varchar author
        text description
        numeric price
        int stock
        varchar cover_url
        boolean enabled
        bigint category_id FK
        timestamptz created_at
        timestamptz updated_at
    }
    CARTS {
        bigint id PK
        bigint user_id FK
    }
    CART_ITEMS {
        bigint id PK
        bigint cart_id FK
        bigint book_id FK
        int quantity
    }
    ORDERS {
        bigint id PK
        bigint user_id FK
        varchar status
        numeric total
        varchar shipping_name
        varchar shipping_address
        timestamptz created_at
        timestamptz updated_at
    }
    ORDER_ITEMS {
        bigint id PK
        bigint order_id FK
        bigint book_id FK
        varchar title
        numeric unit_price
        int quantity
    }
    CHAT_SESSIONS {
        uuid id PK
        bigint user_id FK "opcional"
        varchar token_hash
        varchar agent_session_id
        int message_count
        timestamptz created_at
        timestamptz last_message_at
    }
```

## Restricciones
| Tabla | Regla |
|---|---|
| todas, salvo `chat_sessions` | `id` generado (`GENERATED ALWAYS AS IDENTITY`) |
| `users` | índice único sobre `lower(email)`; `role` ∈ {`CUSTOMER`, `ADMIN`}; `email` ≤ 254; `password_hash` ≤ 60; `full_name` ≤ 100 |
| `categories` | índice único sobre `lower(name)`; `name` ≤ 50 |
| `books` | `isbn` ISBN-13 (13 dígitos); `title` ≤ 200; `author` ≤ 150; `description` opcional (la API admite 5000 caracteres); `cover_url` opcional ≤ 500 (la API solo admite URL `http` o `https`); `price` `numeric(10,2) > 0`; `stock >= 0`; `category_id` obligatorio |
| `carts` | `user_id` único |
| `cart_items` | único (`cart_id`, `book_id`); `quantity > 0` |
| `orders` | `total` `numeric(12,2)`; `shipping_name` ≤ 100; `shipping_address` ≤ 300 |
| `order_items` | `quantity > 0`; `title` y `unit_price` son copias congeladas |
| `chat_sessions` | `id` UUID; `user_id` opcional (nulo = conversación anónima); `token_hash` y `agent_session_id` obligatorios; no guarda el contenido de los mensajes. Ver [08](08-chatbot.md#datos) |

Índices adicionales: `books(category_id)`, `orders(user_id, created_at desc)`, `orders(status)`, `chat_sessions(last_message_at)` (borrado de inactivas).

## Ciclo de vida del pedido

```mermaid
stateDiagram-v2
    [*] --> PENDING: checkout (descuenta stock)
    PENDING --> PAID: pago simulado
    PENDING --> CANCELLED: cliente o admin
    PAID --> SHIPPED: admin
    PAID --> CANCELLED: admin
    SHIPPED --> DELIVERED: admin
    DELIVERED --> [*]
    CANCELLED --> [*]
```

El administrador también puede marcar `PENDING → PAID`. Pasar a `CANCELLED` repone el stock.

## Concurrencia
- Stock: actualización condicional (`UPDATE books SET stock = stock - :q WHERE id = :id AND enabled AND stock >= :q`); si afecta 0 filas se revierte la transacción. Los libros se procesan ordenados por `id` para evitar interbloqueos.
- Checkout: bloqueo pesimista sobre el carrito; un segundo envío lo encuentra vacío.
- Cambios de estado: bloqueo de la fila del pedido antes de validar la transición.

## Migraciones (Flyway)
- `V1__schema.sql`: tablas, restricciones e índices.
- `V2__seed_categories.sql`: categorías iniciales.
- `V3__unicode_collation.sql`: collation ICU en títulos, autores y categorías, para que búsqueda y orden traten bien los acentos con cualquier locale del servidor.
- `V4__chat_sessions.sql`: tabla `chat_sessions` (se añade en el hito M6).
- `db/dev/R__sample_books.sql`: libros ficticios, solo con el perfil `dev`.
