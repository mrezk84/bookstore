# M5 · Frontend Angular

Estado: **implementado** · Hito: [M5](../07-plan-de-implementacion.md#m5--frontend)

## Objetivo
Crear en `frontend/` la aplicación Angular que cubre la tienda y el panel de administración sobre la API ya implementada (M1–M4).

Fuente de verdad: [05 · Frontend](../05-frontend.md) (rutas, piezas, pantallas) y [04 · API](../04-api.md) (contrato y errores).

## Requisitos que cubre
- [RF-01 a RF-14](../01-requisitos-funcionales.md), en su parte de interfaz.
- [RNF-04](../02-requisitos-no-funcionales.md) (token en `sessionStorage`, sin `innerHTML` con datos no confiables), RNF-16 (responsive y accesible), RNF-17 (carga, vacío y error), RNF-20 (pruebas), RNF-21 (CI).

## Fuera de alcance
- `ChatWidget` y `ChatService` (M6).
- Docker del frontend, Content-Security-Policy de producción y prueba de extremo a extremo (M7).
- Cambios en el backend. Si aparece un defecto o un faltante en la API, se avisa antes de tocarlo.
- SSR, multi-idioma y lo excluido en [00](../00-overview.md#fuera-de-alcance).

## Diseño

### Base
- Angular 22 con CLI: standalone, signals, zoneless y `OnPush` (valores por defecto), rutas con `loadComponent`, formularios reactivos.
- Pruebas con el runner por defecto del CLI (Vitest), `HttpTestingController` y `RouterTestingHarness`.
- Estilos: CSS propio con variables globales, sin librería de componentes (ver D-2).
- `apiUrl = '/api/v1'` en `src/environments/`. En desarrollo, `proxy.conf.json` envía `/api/**` a `http://localhost:8080`.
- Locale `es`; moneda USD definida en un único punto de configuración.

### Estructura
```
frontend/src/app/
├── core/       # modelos, servicios, interceptores, guards, errores
├── shared/     # Header, BookCard, Pagination, StatusBadge, EmptyState, ErrorMessage
└── features/   # catalog, auth, cart, checkout, orders, admin, not-found
```

### Sesión
- `AuthService` guarda `accessToken`, usuario y vencimiento (`expiresIn`) en `sessionStorage`. Al arrancar descarta un token vencido.
- El registro devuelve `User` sin token: después se inicia sesión automáticamente con las mismas credenciales.
- `authInterceptor` solo agrega el header si la URL empieza por `apiUrl`.
- `errorInterceptor` convierte `ProblemDetail` en un tipo `ApiError { status, code, detail, errors, bookId, availableStock }`. Ante 401 (salvo login) cierra sesión y va a `/login?returnUrl=…`.
- `returnUrl` solo acepta rutas internas (empieza por `/` y no por `//`).
- `customerGuard` y `adminGuard`: sin sesión van a `/login`; con otro rol, a `/`.

### Catálogo (RF-01–03)
- `q`, `categoryId`, `sort` y `page` viven en los query params; la página se deriva de ellos. Cambiar un filtro vuelve a la página 0.
- La búsqueda espera unos 300 ms y las respuestas obsoletas se cancelan.
- "Agregar al carrito": agrega 1 unidad. Deshabilitado sin stock; el visitante va al login; no se muestra al administrador (la API le responde 403).

### Carrito, checkout y pedidos (RF-06–10)
- `CartService` refleja siempre la respuesta del servidor; se carga al iniciar sesión de cliente y se vacía al cerrarla.
- Los controles se bloquean mientras hay una petición en curso (evita el doble envío).
- Errores: `INSUFFICIENT_STOCK` muestra el máximo disponible; `BOOK_UNAVAILABLE` identifica el libro; `TOTAL_CHANGED` recarga el carrito y pide revisarlo; `EMPTY_CART` vuelve al carrito.
- Una línea con `available: false` se marca y bloquea "Finalizar compra".
- `expectedTotal` es el `total` del carrito que se está mostrando.
- Pagar y cancelar solo en `PENDING`. Cancelar pide confirmación dentro de la página (sin `window.confirm`). Ante 409 se recarga el pedido.

### Administración (RF-11–14)
- Libros: lista con `q`, categoría, estado y paginación; deshabilitar y volver a habilitar.
- `stock` solo en el alta. En la edición no se envía; se ajusta con un control aparte (`delta`).
- Categorías: alta, renombre y baja; mensajes para `CATEGORY_NAME_TAKEN` y `CATEGORY_IN_USE`.
- Pedidos: filtro por estado y solo las transiciones del [ciclo de vida](../03-modelo-de-datos.md#ciclo-de-vida-del-pedido).
- Los errores `VALIDATION_ERROR` se muestran junto a cada campo.

### Validaciones de formularios
Replican las del backend: contraseña de 8 caracteres a 72 bytes, nombre ≤ 100, envío (nombre ≤ 100, dirección ≤ 300), ISBN de 13 dígitos, título ≤ 200, autor ≤ 150, descripción ≤ 5000, precio > 0 con 2 decimales, stock entre 0 y 1 000 000, portada `http(s)` ≤ 500, categoría ≤ 50 y obligatoria en el libro.

## Archivos
| Archivo | Cambio |
|---|---|
| `frontend/**` | Proyecto nuevo (reemplaza el `README.md` actual) |
| `.github/workflows/frontend.yml` | Nuevo: `npm ci`, pruebas y build |
| `README.md` | Cómo ejecutar el frontend, estado y hoja de ruta |
| `docs/spec/07-plan-de-implementacion.md` | Marcar tareas |
| `docs/spec/05-frontend.md`, `00-overview.md` | Solo lo que cambie al implementar |

## Tareas

### M5.0 · Base
- [x] `ng new` en `frontend/`, estructura, estilos base, entornos y proxy
- [x] Modelos de la API, `ApiError` y componentes compartidos
- [x] Workflow de CI del frontend

### M5.1 · Catálogo y detalle
- [x] `BookService`, `CategoryService`
- [x] `CatalogPage`, `BookDetailPage`, `NotFoundPage`

### M5.2 · Autenticación
- [x] `AuthService`, interceptores y guards
- [x] `LoginPage`, `RegisterPage`, `Header` con sesión

### M5.3 · Carrito y pedidos
- [x] `CartService`, `OrderService`
- [x] `CartPage`, `CheckoutPage`, `OrderListPage`, `OrderDetailPage`

### M5.4 · Administración
- [x] `AdminBookListPage`, `AdminBookFormPage`
- [x] `AdminCategoriesPage`
- [x] `AdminOrderListPage`, `AdminOrderDetailPage`

### Cierre
- [x] README, plan y specs; revisión manual en navegador

## Criterios de aceptación
1. Existen todas las rutas de [05](../05-frontend.md#rutas) con su guard y carga diferida.
2. Los criterios de RF-01 a RF-14 se pueden recorrer desde la interfaz.
3. Los filtros del catálogo sobreviven a recargar y a atrás/adelante.
4. Un token vencido lleva al login y, al entrar, se vuelve a la página de origen.
5. El token nunca se envía fuera de la API propia.
6. Cada pantalla tiene estados de carga, vacío (si aplica) y error.
7. Se usa sin desplazamiento horizontal a 360 px y se puede operar con teclado.
8. Las pruebas y el build de producción pasan en local y en CI.

## Pruebas
- Unitarias: `AuthService` (restaurar, vencido, logout), `CartService`, servicios de API (URL y parámetros), interceptores, guards.
- Componentes: formularios de registro, checkout y libro; catálogo sincronizado con la URL; acciones de pedido según el estado.
- Comandos: `npm test` y `npm run build`.
- Manual: backend con perfil `dev` y `ng serve`; recorrido registro → compra → envío por el admin.

## Decisiones tomadas
| # | Decisión |
|---|---|
| D-1 | Node `24.23.0`, fijado en `frontend/.nvmrc` |
| D-2 | CSS propio |
| D-3 | Un solo PR |
| D-4 | USD |

## Verificación
- 28 pruebas y build de producción en local.
- Recorrido en navegador contra el backend (perfil `dev`, PostgreSQL temporal): registro con `returnUrl`, carrito, checkout, pago, envío por el admin, categoría en uso, deshabilitar y habilitar un libro, búsqueda y atrás.
- Sin desplazamiento horizontal a 360 px.
- Sin verificar: la CI (se ejecuta al abrir el PR) y la operación completa solo con teclado.
