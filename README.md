<div align="center">

# 📚 Bookstore

**Tienda de libros en línea con API Spring Boot y frontend Angular**

![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white)
[![Backend](https://github.com/mrezk84/bookstore/actions/workflows/backend.yml/badge.svg)](https://github.com/mrezk84/bookstore/actions/workflows/backend.yml)
![Angular](https://img.shields.io/badge/Angular-22-DD0031?logo=angular&logoColor=white)
[![Frontend](https://github.com/mrezk84/bookstore/actions/workflows/frontend.yml/badge.svg)](https://github.com/mrezk84/bookstore/actions/workflows/frontend.yml)

[¿De qué se trata?](#-de-qué-se-trata) ·
[Estado actual](#-estado-actual) ·
[Inicio rápido](#-inicio-rápido) ·
[API](#-api) ·
[Especificación](docs/spec/README.md)

</div>

---

## 💡 ¿De qué se trata?

**Bookstore** es una tienda de libros en línea; en la web se llama **Entretomos**. La meta es que cualquier persona pueda explorar un catálogo, que los clientes registrados compren y que un administrador gestione los libros, el stock y los pedidos. Un asistente conversacional ayudará a encontrar libros y a usar la tienda.

> [!NOTE]
> **Proyecto en desarrollo.** Ya funcionan la API y la interfaz web: catálogo, cuentas, compras con pago simulado y administración. Falta el asistente.

## 👥 ¿Quién la usa y qué podrá hacer?

| Persona | Qué podrá hacer en la versión completa |
|---|---|
| 👀 **Visitante** | Explorar el catálogo, buscar libros, ver su detalle, registrarse y consultar al asistente |
| 🛒 **Cliente** | Además: llenar un carrito, comprar, y ver o cancelar sus pedidos |
| 🔑 **Administrador** | Gestionar libros, categorías, stock y pedidos |

### Así será una compra

```mermaid
flowchart LR
    A["🔎 Buscar<br/>un libro"] --> B["👤 Iniciar<br/>sesión"] --> C["🛒 Agregar<br/>al carrito"] --> D["📦 Confirmar<br/>el pedido"] --> E["💳 Pagar<br/>(simulado)"] --> F["🚚 Seguir<br/>el envío"]
```

El pago es **simulado**: no se cobra dinero ni se usa una pasarela de pago real.

## 📍 Estado actual

| Funcionalidad | Estado |
|---|---|
| Consultar, crear, editar y borrar libros y categorías | ✅ Disponible |
| Registro e inicio de sesión | ✅ Disponible |
| Permisos: solo el administrador modifica el catálogo | ✅ Disponible |
| Búsqueda, filtros, orden y paginación del catálogo | ✅ Disponible |
| Carrito, compra y pedidos | ✅ Disponible |
| Gestión de stock y pedidos | ✅ Disponible |
| Interfaz web en Angular | ✅ Disponible |
| [Asistente de ayuda con Claude](docs/spec/08-chatbot.md) | 🧪 Implementado, sin evaluar con la API real |

El proyecto sigue un enfoque guiado por [especificación](docs/spec/README.md): primero se define cada funcionalidad y después se implementa.

## 🏛️ Arquitectura

La interfaz web habla con una API REST, que aplica los permisos y guarda los datos en PostgreSQL. Las líneas punteadas indican lo que falta construir.

```mermaid
flowchart LR
    W["Angular"] -- "REST + JWT" --> S
    subgraph API["Spring Boot"]
        S["Spring Security"] --> C["Controllers"] --> V["Services"] --> R["Repositories"]
    end
    R --> P[("PostgreSQL")]
    V -. "chatbot (opcional)" .-> A["API de Claude"]
```

## 🚀 Inicio rápido

### Requisitos

- Java 25
- Node `^22.22.3`, `^24.15.0` o `>=26`, para el frontend
- PostgreSQL instalado, o Docker para levantarlo con Compose
- Docker, para ejecutar las pruebas

No hace falta instalar Maven: el proyecto incluye su *wrapper*.

### 1. Clonar

```bash
git clone https://github.com/mrezk84/bookstore.git
cd bookstore
```

### 2. Crear la base de datos

La aplicación usa una base `bookstore`. Las tablas se crean solas al arrancar (Flyway).

Con PostgreSQL instalado:

```bash
createdb -h localhost -U postgres bookstore
```

O con Docker: define `DB_PASSWORD` en un archivo `.env` (copia de `.env.example`) y ejecuta:

```bash
docker compose up -d
```

El contenedor usa el puerto `5433`; añade `spring.datasource.url=jdbc:postgresql://localhost:5433/bookstore` en el paso siguiente.

### 3. Configurar

Crea `backend/application-local.properties`. Git ignora este archivo.

```properties
spring.datasource.password=tu-contraseña-de-postgres

# Obligatorio: al menos 32 bytes (por ejemplo: openssl rand -base64 48)
app.security.jwt-secret=

# Primer administrador: solo se crea si todavía no existe ninguno
app.security.admin-email=
app.security.admin-password=
```

También puedes usar variables de entorno; están descritas en [`.env.example`](.env.example). Spring no carga archivos `.env` automáticamente.

### 4. Ejecutar

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

El perfil `dev` carga libros de ejemplo y muestra el SQL. Para arrancar sin ellos, omite la opción.

La API queda disponible en `http://localhost:8080`.

### 5. Arrancar el frontend

En otra terminal:

```bash
cd frontend
npm ci
npm start
```

Abre `http://localhost:4200`. Más detalles en [frontend/README.md](frontend/README.md).

### 6. Probar

```bash
cd backend
./mvnw test
```

Las del frontend: `cd frontend && npm test -- --watch=false`.

Las pruebas necesitan un PostgreSQL y **borran los datos** de la base que usan, nunca la de la aplicación. Hay dos opciones:

- **Con Docker en ejecución** (por defecto): levantan un PostgreSQL desechable con Testcontainers.
- **Con tu PostgreSQL instalado:** crea una base cuyo nombre termine en `_test` y pásala por variables de entorno. Si el nombre no termina en `_test`, las pruebas se niegan a ejecutarse.

```bash
createdb -h localhost -U postgres bookstore_test
TEST_DB_URL=jdbc:postgresql://localhost:5432/bookstore_test \
TEST_DB_PASSWORD='tu-contraseña' ./mvnw test
```

## 🔌 API

| Método | Ruta | Acceso |
|---|---|---|
| `POST` | `/api/v1/auth/register` | 🌐 Público |
| `POST` | `/api/v1/auth/login` | 🌐 Público |
| `GET` | `/api/v1/books`, `/api/v1/books/{id}` | 🌐 Público |
| `GET` | `/api/v1/categories` | 🌐 Público |
| `GET` | `/actuator/health` | 🌐 Público |
| `GET` `POST` `PUT` `DELETE` | `/api/v1/cart/**` | 👤 `CUSTOMER` |
| `GET` `POST` | `/api/v1/orders/**` | 👤 `CUSTOMER` |
| `GET` `POST` `PUT` `DELETE` `PATCH` | `/api/v1/admin/books/**` | 🔑 `ADMIN` |
| `POST` `PUT` `DELETE` | `/api/v1/admin/categories/**` | 🔑 `ADMIN` |
| `GET` `PATCH` | `/api/v1/admin/orders/**` | 🔑 `ADMIN` |

Cualquier otra ruta está denegada. El [contrato completo](docs/spec/04-api.md) detalla cuerpos, errores y códigos.

### Administración

- `DELETE /api/v1/admin/books/{id}` **deshabilita** el libro (no lo borra, para conservar el historial); se vuelve a habilitar con `PUT` y `"enabled": true`.
- El `stock` solo se envía al crear. Después se ajusta de forma relativa con `PATCH /api/v1/admin/books/{id}/stock` y `{"delta": -2}`; nunca queda negativo (409).
- Una categoría con libros no se puede eliminar (409 `CATEGORY_IN_USE`).
- `PATCH /api/v1/admin/orders/{id}/status` aplica el ciclo de vida del pedido; cancelar repone el stock.

### Buscar en el catálogo

| Parámetro | Descripción | Por defecto |
|---|---|---|
| `q` | Texto en título, autor o ISBN (máx. 100) | |
| `categoryId` | Filtra por categoría | |
| `sort` | `title`, `price` o `createdAt`, con `,asc` o `,desc` | `title,asc` |
| `page` | Página, desde 0 | `0` |
| `size` | Libros por página (máx. 100) | `12` |

```bash
curl -s 'localhost:8080/api/v1/books?q=faro&sort=price,desc&size=5'
```

<details>
<summary><b>Ejemplo de uso</b></summary>

<br>

Registrar un cliente:

```bash
curl -s localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"ana@example.com","password":"una-clave-segura","fullName":"Ana Pérez"}'
```

Iniciar sesión como administrador (la respuesta incluye `accessToken`):

```bash
curl -s localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"<email-admin>","password":"<contraseña>"}'
```

Crear una categoría y un libro:

```bash
curl -s localhost:8080/api/v1/admin/categories \
  -H "Authorization: Bearer <accessToken>" -H 'Content-Type: application/json' \
  -d '{"name":"Ensayo"}'

curl -s localhost:8080/api/v1/admin/books \
  -H "Authorization: Bearer <accessToken>" -H 'Content-Type: application/json' \
  -d '{"isbn":"9780000000059","title":"Mi libro","author":"Autora","price":12.50,"stock":5,"categoryId":1}'
```

</details>

## 🔐 Seguridad

- API sin estado con tokens JWT (HS256) de 60 minutos.
- Contraseñas cifradas con BCrypt.
- El registro público solo crea cuentas de cliente.
- Rutas denegadas por defecto.
- CORS limitado a los orígenes configurados (`http://localhost:4200` por defecto).
- Errores en formato `ProblemDetail`, sin detalles internos.
- Secretos fuera del repositorio.

**Limitaciones conocidas:** todavía no hay límite de intentos de inicio de sesión ni revocación de tokens.

## 🗂️ Estructura

```
bookstore/
├── backend/        # API Spring Boot
├── frontend/       # Aplicación Angular
└── docs/spec/      # Especificación del proyecto
```

## 📖 Documentación

| Documento | Contenido |
|---|---|
| [Visión general](docs/spec/00-overview.md) | Objetivos, alcance y decisiones por confirmar |
| [Requisitos funcionales](docs/spec/01-requisitos-funcionales.md) | Historias de usuario y criterios de aceptación |
| [Requisitos no funcionales](docs/spec/02-requisitos-no-funcionales.md) | Seguridad, calidad y rendimiento |
| [Modelo de datos](docs/spec/03-modelo-de-datos.md) | Diagrama entidad-relación y reglas |
| [API REST](docs/spec/04-api.md) | Contrato de la API |
| [Frontend](docs/spec/05-frontend.md) | Rutas, componentes y pantallas |
| [Arquitectura](docs/spec/06-arquitectura.md) | Capas, flujos y deuda técnica |
| [Plan de implementación](docs/spec/07-plan-de-implementacion.md) | Hitos y tareas |
| [Chatbot](docs/spec/08-chatbot.md) | Asistente de ayuda; está apagado por defecto y [así se publica el agente](agents/bookstore-assistant/README.md) |

## 🧭 Hoja de ruta

| Hito | Alcance | Estado |
|---|---|---|
| M1 | Base y seguridad | ✅ Completo |
| M2 | Catálogo | ✅ Completo |
| M3 | Carrito y pedidos | ✅ Completo |
| M4 | Administración | ✅ Completo |
| M5 | Frontend Angular | ✅ Completo |
| M6 | Chatbot | 🧪 Falta la evaluación con la API real |
| M7 | Cierre y despliegue local | ⏳ Pendiente |
