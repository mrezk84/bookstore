# Bookstore

Tienda de libros: backend Spring Boot + frontend Angular.

**Estado:** especificación en revisión; la implementación aún no comienza.

## Estructura
| Carpeta | Contenido |
|---|---|
| [`backend/`](backend/) | API Spring Boot (prototipo inicial) |
| [`frontend/`](frontend/) | Aplicación Angular (pendiente) |
| [`docs/spec/`](docs/spec/README.md) | Especificación |

## Ejecutar el backend actual
Requisitos: Java 25 y PostgreSQL con una base `books`.

```bash
cd backend
export DB_PASSWORD='tu-contraseña'   # o definirla en application-local.properties
./mvnw spring-boot:run
```

`application-local.properties` (en `backend/`) está ignorado por git. Las variables disponibles figuran en [`.env.example`](.env.example); Spring no carga archivos `.env` automáticamente.
