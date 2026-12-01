<div align="center">

# 📚 Bookstore

**Tienda de libros en línea con API Spring Boot y frontend Angular**

![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![JWT](https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white)
![Angular](https://img.shields.io/badge/Angular_22-pendiente-lightgrey?logo=angular&logoColor=white)

[Inicio rápido](#-inicio-rápido) ·
[API](#-api) ·
[Seguridad](#-seguridad) ·
[Especificación](docs/spec/README.md) ·
[Hoja de ruta](#-hoja-de-ruta)

</div>

---

## ✨ Funcionalidades

El proyecto se desarrolla a partir de una [especificación](docs/spec/README.md): primero se define y luego se implementa.

| Funcionalidad | Estado |
|---|---|
| Catálogo de libros y categorías (CRUD básico) | ✅ Disponible |
| Registro e inicio de sesión con JWT | ✅ Disponible |
| Roles `CUSTOMER` y `ADMIN` | ✅ Disponible |
| Búsqueda, filtros y paginación | 🗓️ Planificado |
| Carrito, checkout y pedidos | 🗓️ Planificado |
| Panel de administración | 🗓️ Planificado |
| Frontend Angular | 🗓️ Planificado |
| [Chatbot de ayuda con Claude](docs/spec/08-chatbot.md) | 📝 Diseñado |

## 🏛️ Arquitectura

```mermaid
flowchart LR
    W["Angular<br/><i>planificado</i>"] -. "REST + JWT" .-> S
    subgraph API["Spring Boot"]
        S["Spring Security"] --> C["Controllers"] --> V["Services"] --> R["Repositories"]
    end
    R --> P[("PostgreSQL")]
    V -. "chatbot (planificado)" .-> A["API de Claude"]
```

## 🚀 Inicio rápido

### Requisitos

- Java 25
- PostgreSQL con una base de datos llamada `books`

No hace falta instalar Maven: el proyecto incluye su *wrapper*.

### 1. Clonar

```bash
git clone https://github.com/mrezk84/bookstore.git
cd bookstore/backend
```

### 2. Configurar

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

### 3. Ejecutar

```bash
./mvnw spring-boot:run
```

La API queda disponible en `http://localhost:8080`.

### 4. Probar

```bash
./mvnw test
```

Las pruebas usan H2 en memoria: no necesitan PostgreSQL ni modifican tus datos.

## 🔌 API

| Método | Ruta | Acceso |
|---|---|---|
| `POST` | `/api/v1/auth/register` | 🌐 Público |
| `POST` | `/api/v1/auth/login` | 🌐 Público |
| `GET` | `/v1/books`, `/v1/books/{id}` | 🌐 Público |
| `POST` `PUT` `DELETE` | `/v1/books/**` | 🔑 `ADMIN` |
| `GET` | `/v1/categories`, `/v1/categories/{id}` | 🌐 Público |
| `POST` `PUT` `DELETE` | `/v1/categories/**` | 🔑 `ADMIN` |

Cualquier otra ruta está denegada. El [contrato completo previsto](docs/spec/04-api.md) incluye carrito, pedidos y administración.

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
curl -s localhost:8080/v1/categories \
  -H "Authorization: Bearer <accessToken>" -H 'Content-Type: application/json' \
  -d '{"idCategory":1,"name":"Novela"}'

curl -s localhost:8080/v1/books \
  -H "Authorization: Bearer <accessToken>" -H 'Content-Type: application/json' \
  -d '{"idBook":1,"title":"1984","category":{"idCategory":1},"enable":true}'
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
├── frontend/       # Aplicación Angular (pendiente)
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
| [Chatbot](docs/spec/08-chatbot.md) | Diseño del asistente de ayuda |

## 🧭 Hoja de ruta

| Hito | Alcance | Estado |
|---|---|---|
| M1 | Base y seguridad | 🚧 En curso |
| M2 | Catálogo | ⏳ Pendiente |
| M3 | Carrito y pedidos | ⏳ Pendiente |
| M4 | Administración | ⏳ Pendiente |
| M5 | Frontend Angular | ⏳ Pendiente |
| M6 | Chatbot | ⏳ Pendiente |
| M7 | Cierre y despliegue local | ⏳ Pendiente |
