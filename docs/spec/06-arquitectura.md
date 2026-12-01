# 06 · Arquitectura

```mermaid
flowchart LR
    B[Navegador · Angular] -->|REST/JSON + JWT| A[Spring Boot]
    A -->|JPA| P[(PostgreSQL)]
```

## Backend
Capas: `controller` → `service` → `repository`.
- Los controladores solo reciben y devuelven **DTOs** (records); nunca entidades.
- Reglas de negocio y transacciones en los servicios.
- Un `@RestControllerAdvice` traduce excepciones de dominio a `ProblemDetail`.

```
com.example.books
├── config/        # seguridad, CORS, propiedades
├── security/      # JWT y carga de usuarios
├── controller/    # público, cliente y admin
├── dto/
├── mapper/
├── service/ (+ impl/)
├── repository/
├── model/
└── exception/
```

## Frontend
```
frontend/src/app
├── core/       # auth, interceptores, guards, modelos, servicios de API
├── shared/     # componentes reutilizables
└── features/   # catalog, auth, cart, orders, admin
```

## Inicio de sesión
```mermaid
sequenceDiagram
    participant U as Angular
    participant API
    participant DB
    U->>API: POST /api/v1/auth/login
    API->>DB: buscar usuario por email
    API->>API: verificar BCrypt y firmar JWT
    API-->>U: accessToken + user
    U->>API: GET /api/v1/cart (Bearer)
    API->>API: validar firma, expiración y rol
    API-->>U: Cart
```

## Checkout
```mermaid
sequenceDiagram
    participant U as Angular
    participant API
    participant DB
    U->>API: POST /api/v1/orders
    API->>DB: BEGIN y bloquear carrito
    API->>API: validar carrito y expectedTotal
    loop por cada libro, ordenado por id
        API->>DB: descontar stock si alcanza
    end
    alt todo correcto
        API->>DB: crear pedido, vaciar carrito, COMMIT
        API-->>U: 201 Order
    else sin stock, no disponible o total distinto
        API->>DB: ROLLBACK
        API-->>U: 409 ProblemDetail
    end
```

## Deuda técnica del código actual
| # | Problema | Ubicación (`backend/`) | Hito |
|---|---|---|---|
| T1 | Todas las operaciones sobre `/v1/books/**` son públicas, incluidas crear, editar y borrar | `security/WebSecurityConfig.java` | M1 |
| T2 | La contraseña se asigna con `.username(...)` en lugar de `.password(...)` | `service/impl/UserServiceImpl.java` | M1 |
| T3 | Usuario inexistente provoca `NullPointerException` | `service/impl/UserServiceImpl.java` | M1 |
| T4 | `findById` devuelve objetos ficticios (id 999) en vez de 404 | `service/impl/*ServiceImpl.java` | M2 |
| T5 | Ids sin `@GeneratedValue` | `model/` | M1 |
| T6 | Entidades expuestas en la API, sin validación | `controller/` | M2 |
| T7 | `ddl-auto=update` en lugar de migraciones | `application.properties` | M1 |
| T8 | `maven.compiler.source/target=21` contradice `java.version=25` | `pom.xml` | M1 |
| T9 | Versión fija del driver PostgreSQL en vez de la gestionada por Spring Boot | `pom.xml` | M1 |
| T10 | Código comentado y `BookRepoImpl` sin uso | varios | M2 |

Rutas relativas a `src/main/java/com/example/books/`, salvo `pom.xml` y `application.properties`.

La contraseña de base de datos que estaba en `application.properties` se externalizó antes del primer commit.
