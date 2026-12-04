# 07 · Plan de implementación

Cada hito termina con pruebas en verde y un pull request.

## M1 · Base y seguridad
- [x] Actualizar a Spring Boot 4.2.0 y corregir `pom.xml` (T8, T9)
- [x] Añadir validación y resource server
- [x] Añadir Flyway y Actuator
- [x] `V1__schema.sql` y entidades de catálogo y usuarios (T4, T5, T7); carrito y pedidos tendrán entidades en M3
- [x] Registro, login, JWT, reglas por rol, CORS y admin inicial (RF-04, 05, 15; T1–T3)
- [x] Manejo global de errores de seguridad y validación con `ProblemDetail`
- [x] Pruebas de seguridad y catálogo sobre PostgreSQL
- [x] PostgreSQL local con Docker Compose y Testcontainers
- [x] CI del backend

**Hecho cuando:** las pruebas de permisos y autenticación pasan.

## M2 · Catálogo (backend)
- [x] Libros y categorías con DTOs, búsqueda, filtros y paginación (RF-01–03; T6, T10)

**Hecho cuando:** el contrato de `/books` y `/categories` está probado.

## M3 · Carrito y pedidos (backend)
- [x] Carrito (RF-06)
- [x] Checkout transaccional, pago simulado, historial y cancelación (RF-07–10)

**Hecho cuando:** la prueba de compra concurrente de la última unidad pasa.

## M4 · Administración (backend)
- [x] Libros, categorías, stock y pedidos (RF-11–14)

## M5 · Frontend
- [x] `ng new` en `frontend/`, estructura, proxy y CI
- [x] M5.1 Catálogo y detalle
- [x] M5.2 Autenticación, interceptores y guards
- [x] M5.3 Carrito, checkout y pedidos
- [x] M5.4 Panel de administración

## M5.5 · Rediseño de la tienda
- [x] Diseño profesional de librería en línea. Ver [el spec](implementacion/m5.5-diseno-tienda.md)

**Hecho cuando:** se cumplen los criterios de aceptación del spec.

## M6 · Chatbot
Requiere M2, M3 y M5.1–M5.2. Ver [08](08-chatbot.md) y [el spec del hito](implementacion/m6-chatbot.md).
- [x] Definición del agente y del entorno en `agents/`
- [x] `ChatAgentGateway`, herramientas, sesiones y límites (RNF-22–24, 26)
- [x] Endpoints de chat con streaming (RF-16–18)
- [x] `ChatWidget` en Angular (RNF-25)
- [ ] Pruebas con un gateway simulado y evaluación con preguntas reales

**Hecho cuando:** las pruebas de aislamiento entre usuarios y de límites pasan, y la evaluación se revisó.

## M7 · Cierre
- [ ] Docker Compose completo (base, backend, frontend)
- [ ] Prueba de extremo a extremo: registro → compra → envío por admin
- [ ] Verificación de RNF-12 y RNF-16
- [ ] README con instrucciones finales
