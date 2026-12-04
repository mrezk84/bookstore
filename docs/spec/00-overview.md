# 00 · Visión general

Estado: **borrador para revisión** · Fecha: 2026-12-01

## Visión
Tienda de libros en línea donde cualquier persona puede explorar el catálogo, los clientes registrados compran, y un administrador gestiona libros, stock y pedidos.

## Objetivos del MVP
1. Catálogo público con búsqueda, filtros y paginación.
2. Registro e inicio de sesión con JWT y roles.
3. Carrito, checkout y seguimiento de pedidos sin vender más unidades que el stock disponible.
4. Panel de administración de libros, categorías, stock y pedidos.
5. [Chatbot de ayuda](08-chatbot.md) para encontrar libros, usar la tienda y consultar pedidos propios.

## Fuera de alcance
- Pasarela de pago real (el pago se **simula**).
- Envíos con transportistas, impuestos, cupones y facturación.
- Reseñas, listas de deseos y recomendaciones.
- Recuperación de contraseña y envío de correos.
- Refresh tokens, login social y multi-idioma.
- Subida de imágenes (la portada es una URL).
- Carrito para visitantes anónimos.

## Actores
| Actor | Rol técnico | Puede |
|---|---|---|
| Visitante | sin token | Ver catálogo, buscar, ver detalle, registrarse |
| Cliente | `CUSTOMER` | Lo anterior + carrito, checkout, pagar (simulado), ver y cancelar sus pedidos |
| Administrador | `ADMIN` | Ver catálogo + gestionar libros, categorías, stock y pedidos |

## Stack
| Capa | Tecnología | Notas |
|---|---|---|
| Backend | Java 25, Spring Boot 4.2.0 | |
| Seguridad | Spring Security + OAuth2 Resource Server (JWT HS256) | `spring-boot-starter-security-oauth2-resource-server` |
| Persistencia | Spring Data JPA, PostgreSQL, Flyway | |
| Build backend | Maven (wrapper incluido) | |
| Frontend | Angular 22, standalone, signals | Requiere Node `^22.22.3`, `^24.15.0` o `>=26` |
| Chatbot | API de Claude (Managed Agents, SDK de Java) | Ver [08](08-chatbot.md) |
| Entorno local | Docker Compose | PostgreSQL desde M1; entorno completo en M7 |

## Convenciones
- Código e identificadores en inglés; documentación y textos de la UI en español.
- Moneda única, importes con 2 decimales.
- Fechas en UTC, formato ISO-8601.

## Decisiones por confirmar
| # | Tema | Propuesta del spec |
|---|---|---|
| D1 | Moneda a mostrar | ✅ **Decidido:** USD, configurable en el frontend |
| D2 | Base de datos local | ✅ **Decidido:** base nueva `bookstore`, sin migrar los datos de `books` |
| D3 | Almacenamiento del token | ✅ **Decidido:** `sessionStorage` (ver RNF-04) |
| D4 | Pago | Simulado por el propio cliente (`POST /orders/{id}/pay`) |
| D5 | Integración del chatbot | ✅ **Decidido:** Managed Agents |
| D6 | Modelo del chatbot | ✅ **Decidido:** `claude-opus-5-5`; comparar con `claude-haiku-5-5` al evaluar |
| D7 | Límites de gasto y retención del chat | ✅ **Decidido:** valores de [08](08-chatbot.md#límites-de-costo-y-abuso) |
