# M6 · Chatbot de ayuda

Estado: **implementado, sin evaluar con la API real** · Hito: [M6](../07-plan-de-implementacion.md#m6--chatbot)

## Objetivo
Un asistente de solo lectura, en español, que busca libros del catálogo, explica cómo usar la tienda e informa sobre los pedidos propios.

Fuente de verdad: [08 · Chatbot](../08-chatbot.md) (herramientas, instrucciones, API, flujo, datos, límites y pruebas). Este documento solo añade cómo se implementa.

Dependencias (M2, M3, M5.1–M5.2): completas.

## Requisitos que cubre
- [RF-16 a RF-18](../01-requisitos-funcionales.md#chatbot).
- [RNF-22 a RNF-26](../02-requisitos-no-funcionales.md); también RNF-20 (pruebas) y RNF-21 (CI).

## Fuera de alcance
- Acciones que modifiquen datos (comprar, pagar, cancelar, administrar).
- Historial visible de conversaciones anteriores, o recuperarlo al recargar la página.
- Texto palabra por palabra: se envía cada mensaje completo (`message`).
- Límites compartidos entre varias instancias del backend.
- Docker Compose y prueba de extremo a extremo (M7).

## Diseño

### Integración
- SDK `com.anthropic:anthropic-java` **3.17.0** (última en Maven Central al escribir esto), Managed Agents en beta (D5).
- `ChatAgentGateway` es la única pieza que conoce el SDK: crear sesión, ejecutar un turno (recibe un ejecutor de herramientas y un receptor de eventos) y borrar sesión. Implementación: `ManagedAgentGateway`, que conduce el turno sobre `SessionApi`; `AnthropicSessionApi` adapta esa interfaz al SDK. Las pruebas usan versiones simuladas.
- Con `CHAT_ENABLED=false` (por defecto) no se crea el cliente: la aplicación arranca sin clave y el chat responde 503 `CHAT_UNAVAILABLE`.
- Con `CHAT_ENABLED=true` y sin clave o ids, la aplicación no arranca y dice qué falta.

### Definición del agente
- `agents/bookstore-assistant/`: `agent.md` (modelo, prompt de sistema y las cinco herramientas propias, sin herramientas integradas) y `environment.yaml` (red `limited`, sin hosts).
- Se sincroniza con `ant apply`, que lo ejecuta una persona con su cuenta. Los ids resultantes van en `CHAT_AGENT_ID` y `CHAT_ENVIRONMENT_ID`.

### API y seguridad
- `ChatController` con los tres endpoints de [08](../08-chatbot.md#api), públicos en `WebSecurityConfig`. Un JWT inválido sigue dando 401.
- El despacho asíncrono del streaming debe permitirse en la cadena de seguridad.
- Solo un `CUSTOMER` queda ligado a la conversación. Un administrador se trata como anónimo.
- `chatToken`: 32 bytes aleatorios; se guarda su SHA-256 y se compara en tiempo constante.
- Id inexistente, token erróneo, JWT ausente o de otro usuario: siempre 404 `NOT_FOUND`.
- `X-Chat-Token` se añade a los headers permitidos por CORS.
- La respuesta usa `SseEmitter` sobre un hilo virtual, sin transacción de base abierta mientras se espera a Claude.
- Antes de abrir el stream, los errores son `ProblemDetail` con su estado HTTP; después, evento `error`.

| Caso | Respuesta |
|---|---|
| Texto vacío o de más de 1000 caracteres | 400 `VALIDATION_ERROR` |
| Ya hay un mensaje en curso en la conversación | 409 `CONFLICT` |
| Demasiados mensajes desde la IP | 429 `RATE_LIMITED` |
| 20 mensajes, presupuesto agotado o 200 conversaciones del día | 429 `CHAT_LIMIT_REACHED` |
| Chat apagado, fallo de Anthropic o más de 60 s | 503 `CHAT_UNAVAILABLE` |

### Herramientas
- `ChatToolExecutor` recibe nombre, JSON de entrada y el `userId` de la conversación. Valida tipos y rangos y rechaza campos desconocidos.
- Reutiliza los servicios existentes y devuelve records propios, sin dirección, nombre ni email.
- `search_books` necesita filtrar por `maxPrice`: se añade a `BookSpecifications` sin cambiar la API pública del catálogo.
- Un error de herramienta vuelve al agente como resultado con error; no corta el turno.
- Máximo de 10 llamadas a herramientas por mensaje.

### Turno
Sigue el [flujo de 08](../08-chatbot.md#flujo): abrir stream, enviar, responder herramientas, terminar en `idle` que no sea `requires_action`. Al reconectar se listan los eventos y se descartan duplicados. A los 60 s se interrumpe la sesión.

Si el navegador cierra la conexión, el turno termina igualmente, para no dejar la sesión esperando una herramienta.

### Límites
- `message_count` se reserva con un `UPDATE` condicional (`< 20`), antes de llamar a Anthropic.
- Por IP, por día en toda la tienda y mensaje en curso: contadores en memoria. **Se reinician al reiniciar el backend**; el tope de gasto del workspace es la red de seguridad.
- La IP es la de la conexión; no se confía en `X-Forwarded-For`. Detrás de un proxy habrá que configurarlo (M7).
- Presupuesto por sesión fijado al crearla.
- Tarea diaria que borra en Anthropic y en la base las conversaciones inactivas 30 días; si falla el borrado remoto, reintenta en la siguiente pasada.
- La limpieza y sus reintentos **solo ocurren con `CHAT_ENABLED=true`**. Con el chat apagado, los datos remotos permanecen en Anthropic hasta que se reactive (o se borren a mano en la consola).
- No se borra una conversación con un mensaje en curso; queda marcada para la limpieza.

### Frontend
- `ChatService` (`core/`): `fetch` con `Authorization` propio y lector de SSE. `id` y `chatToken` solo en memoria.
- `ChatWidget` (`shared/`): botón flotante fuera de `/admin`; la conversación se crea al enviar el primer mensaje.
- Aviso visible: se conversa con una IA y Anthropic procesa los mensajes (RNF-25).
- Texto plano, sin `innerHTML`. Estados: pensando, buscando, error y límite alcanzado.
- Al iniciar o cerrar sesión se descarta la conversación y se intenta borrar. Si no se puede, la elimina la tarea diaria.
- Accesible: operable con teclado, `Escape` cierra, respuestas anunciadas con `aria-live`; usable a 360 px.
- Si el chat no está disponible, el resto de la tienda no se ve afectado.

## Archivos
| Archivo | Cambio |
|---|---|
| `agents/bookstore-assistant/` | Nuevo |
| `backend/pom.xml` | Dependencia del SDK |
| `backend/…/resources/db/migration/V4__chat_sessions.sql` | Nuevo ([03](../03-modelo-de-datos.md)) |
| `backend/…/chat/` | Nuevo paquete: propiedades, gateway, herramientas, sesiones, límites, limpieza |
| `backend/…/controller/ChatController.java`, `dto/`, `model/`, `repository/` | Chat |
| `backend/…/security/WebSecurityConfig.java` | Rutas del chat y CORS |
| `backend/…/exception/ApiExceptionHandler.java` | Códigos 429 y 503 |
| `backend/…/repository/BookSpecifications.java` | Filtro por precio máximo |
| `backend/…/resources/application.properties`, `.env.example` | Configuración |
| `backend/src/test/…` | Pruebas del chat |
| `frontend/src/app/core/chat.service.ts`, `shared/chat-widget.ts`, `app.ts` | Nuevo y cambios |
| `docs/spec/` (`00`, `05`, `06`, `07`, `08`), `README.md` | Actualizar al terminar |

Paquete `chat/` aparte de las capas de [06](../06-arquitectura.md) para aislar la integración; el controlador, la entidad y el repositorio siguen en sus capas.

## Tareas
- [x] M6.0 Verificar en el SDK 3.17.0: herramientas propias, `user.custom_tool_result`, presupuesto, interrupción, borrado y `effort` en el agente
- [x] M6.1 Dependencia, propiedades, migración y entidad
- [x] M6.2 `ChatToolExecutor` con sus pruebas
- [x] M6.3 Gateway (interfaz, simulado y Anthropic)
- [x] M6.4 Sesiones, límites, endpoints SSE, seguridad y limpieza
- [x] M6.5 Definición del agente en `agents/`
- [x] M6.6 `ChatService` y `ChatWidget`
- [ ] M6.7 Banco de unas 20 preguntas y evaluación con la API real (requiere clave y tu visto bueno al gasto)
- [x] M6.8 README, plan y specs

## Criterios de aceptación
1. Los criterios de RF-16 a RF-18 se cumplen en la evaluación.
2. Ninguna entrada permite leer pedidos de otro usuario ni modificar datos.
3. La clave no aparece en el frontend, en respuestas ni en logs.
4. Cada límite de [08](../08-chatbot.md#límites-de-costo-y-abuso) devuelve su código.
5. Con el chat apagado o Anthropic caído, la tienda funciona igual.
6. Las pruebas automáticas no llaman a Anthropic.
7. El widget avisa de la IA, no interpreta HTML y no aparece en `/admin`.

## Pruebas
- Backend: herramientas (validación, aislamiento, anónimo, sin datos personales); sesiones (token y JWT); límites y concurrencia; eventos SSE; fallo y tiempo agotado; borrado.
- Gateway de Anthropic: orden de eventos, `requires_action`, duplicados y `budget_reached` con el cliente simulado. Su comportamiento real solo se comprueba en M6.7.
- Frontend: lector de SSE (fragmentos cortados), widget (estados, texto con HTML, cambio de sesión) y que el token no salga de la API propia.
- Comandos: `./mvnw -B verify` (Docker o `TEST_DB_URL`), `npm test`, `npm run build`.

## Costo de referencia
Precios de modelos y de Managed Agents en [08 · Integración](../08-chatbot.md#integración). El gasto real por conversación se medirá en M6.7.

## Decisiones tomadas
| # | Decisión |
|---|---|
| D5 | Managed Agents (beta) |
| D6 | `claude-opus-5-5` con `effort: low`, en `agents/bookstore-assistant/agent.md`; comparar con `claude-haiku-5-5` en M6.7 |
| D7 | Los límites de [08](../08-chatbot.md#límites-de-costo-y-abuso) |
| D8 | La evaluación (M6.7) queda pendiente de una cuenta de la consola y la CLI `ant` |
| D9 | El administrador conversa como anónimo |
| D10 | Un solo PR |

## Ajustes al implementar
- El modelo se cambia en `agent.md` y se publica con `ant apply`; no es una variable del backend.
- El límite por IP se aplica también a la creación de conversaciones, con un contador aparte, para que una sola IP no agote el tope diario de la tienda.
- Con el chat apagado no se ejecuta la limpieza ni se reintentan borrados, aunque haya una clave configurada: apagado significa no llamar a Anthropic. Antes de retirar el chat hay que dejar que la limpieza vacíe `chat_sessions` o borrar las sesiones en la consola.
- Un rechazo del modelo (`refusal`) responde con un mensaje fijo.
- Si falla el borrado remoto, o hay un mensaje en curso, `DELETE` responde 204 y la conversación queda cerrada. La limpieza lo reintenta solo con `CHAT_ENABLED=true`; mientras esté apagado, los datos remotos permanecen.
- Si no se puede guardar el registro local, se borra la sesión recién creada. Queda sin cubrir que se pierda la respuesta de Anthropic o que el proceso caiga entre ambos pasos: esas sesiones solo se ven en la consola.

## Verificación
- Backend: 156 pruebas con un PostgreSQL 18 temporal (`TEST_DB_URL`). No se ejecutó con Testcontainers.
- Frontend: 58 pruebas y build de producción.
- Navegador: widget contra un servidor simulado, en ventana normal y a 360 px.
- Sin verificar: el comportamiento real contra Anthropic (incluida la sincronización con `ant apply`), la CI y el uso solo con teclado.
