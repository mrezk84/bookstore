# 02 · Requisitos no funcionales

## Seguridad
- **RNF-01** Contraseñas con BCrypt; nunca se devuelven ni se registran en logs.
- **RNF-02** API stateless: JWT firmado con HS256, clave en `JWT_SECRET` (mínimo 32 bytes; la aplicación no arranca sin ella), expiración 60 minutos. Claims: `sub` (id de usuario), `email`, `role`, `iat`, `exp`.
- **RNF-03** Autorización en el backend, denegando por defecto. Los guards de Angular son solo de experiencia de usuario.
- **RNF-04** El token se guarda en `sessionStorage`. Riesgo aceptado: es legible ante XSS; se mitiga sin `innerHTML` con datos no confiables y con Content-Security-Policy en producción.
- **RNF-05** CORS limitado a los orígenes de `CORS_ALLOWED_ORIGINS` (desarrollo: `http://localhost:4200`). CSRF deshabilitado porque la autenticación va en el header `Authorization`, no en cookies.
- **RNF-06** Secretos solo por variables de entorno o archivos ignorados por git.
- **RNF-07** Limitación conocida del MVP: no hay revocación de tokens ni límite de intentos de login.

## Validación y errores
- **RNF-08** Validación con Jakarta Bean Validation en los DTOs de entrada y restricciones equivalentes en la base de datos.
- **RNF-09** Errores en formato `ProblemDetail` (RFC 9457, sucesor de RFC 7807), sin trazas internas. Los errores de validación agregan `errors: [{field, message}]`; los de negocio, un `code` estable.

## Rendimiento y datos
- **RNF-10** Todas las listas paginadas; `size` máximo 100.
- **RNF-11** Sin consultas N+1 en catálogo y pedidos; `spring.jpa.open-in-view=false`.
- **RNF-12** Objetivo: p95 menor a 500 ms en el catálogo con 10 000 libros en entorno local.
- **RNF-13** El esquema se gestiona solo con Flyway (`ddl-auto=validate`).

## Operación
- **RNF-14** Logs con nivel configurable; SQL visible solo en el perfil de desarrollo.
- **RNF-15** `/actuator/health` público; el resto de Actuator no se expone.

## Usabilidad
- **RNF-16** Diseño responsive desde 360 px; formularios con etiquetas, foco visible y navegación por teclado.
- **RNF-17** Estados de carga, vacío y error en cada pantalla.

## Calidad
- **RNF-18** Pruebas unitarias de reglas de negocio (stock, estados, totales).
- **RNF-19** Pruebas de integración de la API contra PostgreSQL real (Testcontainers), incluyendo permisos por rol y checkout concurrente.
- **RNF-20** Pruebas de frontend para servicios, interceptor, guards y formularios.
- **RNF-21** CI en GitHub Actions que compile y pruebe ambos proyectos.
