# 01 · Requisitos funcionales

Formato: historia de usuario + criterios de aceptación (Dado / Cuando / Entonces).

## Catálogo

### RF-01 · Listar libros
Como visitante quiero ver el catálogo paginado para descubrir libros.
- Dado que hay libros habilitados, cuando abro el catálogo, entonces veo portada, título, autor, precio y disponibilidad, 12 por página.
- Los libros deshabilitados no aparecen.
- El orden por defecto es por título.
- Un libro con stock 0 aparece como "Agotado".

### RF-02 · Buscar, filtrar y ordenar
Como visitante quiero encontrar libros concretos.
- Cuando busco un texto, entonces veo los libros cuyo título, autor o ISBN lo contienen, sin distinguir mayúsculas.
- Cuando elijo una categoría, entonces se combina con la búsqueda.
- Puedo ordenar por título, precio o fecha de alta.
- Si no hay resultados, veo un estado vacío con opción de limpiar filtros.
- Filtros y página se reflejan en la URL.

### RF-03 · Detalle de libro
- Cuando abro un libro habilitado, entonces veo todos sus datos y el botón "Agregar al carrito".
- Si no existe o está deshabilitado, entonces la API responde 404 y la UI muestra "Libro no encontrado".
- Si el stock es 0, el botón está deshabilitado.

## Cuentas

### RF-04 · Registro
- Dado un email no registrado y una contraseña de 8 a 72 caracteres (máximo 72 bytes), cuando me registro, entonces se crea una cuenta `CUSTOMER`.
- Si el email ya existe (sin distinguir mayúsculas), la API responde 409.
- El registro público nunca permite crear un `ADMIN`.

### RF-05 · Inicio y cierre de sesión
- Con credenciales válidas recibo un token de acceso y mis datos básicos.
- Con credenciales inválidas recibo 401 con un mensaje que no revela si el email existe.
- Al cerrar sesión se borra el token en el navegador.
- Cuando el token expira, la UI me lleva al login y conserva la página de retorno.

## Carrito y pedidos

### RF-06 · Gestionar carrito
Como cliente quiero reunir libros antes de comprar.
- Puedo agregar, cambiar la cantidad y quitar libros; el carrito persiste en el servidor.
- Agregar un libro que ya está suma la cantidad.
- Si la cantidad supera el stock, la API responde 409 e informa el máximo disponible.
- Veo subtotales y total con los precios actuales.
- Un visitante que intenta agregar es enviado al login.

### RF-07 · Checkout
- Dado un carrito no vacío, cuando confirmo con nombre, dirección y el total que estoy viendo, entonces se crea un pedido `PENDING`, se descuenta el stock y se vacía el carrito, todo en una sola transacción.
- Cada línea del pedido guarda título y precio del momento de la compra.
- Si algún libro no tiene stock o está deshabilitado, no se crea el pedido y se indica cuál (409).
- Si el total cambió respecto al mostrado, se responde 409 y la UI pide revisar el carrito.
- Dos compras simultáneas de la última unidad: solo una tiene éxito.
- Un doble envío no genera dos pedidos.

### RF-08 · Pago simulado
- Cuando pago un pedido propio `PENDING`, entonces pasa a `PAID`.
- En cualquier otro estado se responde 409.

### RF-09 · Historial de pedidos
- Veo mis pedidos del más reciente al más antiguo, con estado y total, y puedo abrir el detalle.
- Pedir un pedido ajeno responde 404.

### RF-10 · Cancelar pedido
- Como cliente puedo cancelar un pedido propio en `PENDING`; el stock se repone una sola vez.

## Administración

### RF-11 · Gestionar libros
- Puedo crear, editar, deshabilitar y volver a habilitar libros, y listar también los deshabilitados.
- El ISBN es único (409 si se repite).
- Todo libro pertenece a una categoría existente (obligatoria; si no, 400).
- "Eliminar" deshabilita el libro: no se borra para preservar el historial.

### RF-12 · Gestionar categorías
- Puedo crear, renombrar y eliminar categorías.
- El nombre es único sin distinguir mayúsculas.
- No se puede eliminar una categoría con libros asociados (409).

### RF-13 · Gestionar stock
- Puedo ajustar el stock con un incremento o decremento; el resultado nunca es negativo (409).
- El ajuste es relativo para no pisar ventas simultáneas; editar un libro no modifica su stock.

### RF-14 · Gestionar pedidos
- Veo todos los pedidos y filtro por estado.
- Solo se permiten las transiciones del [ciclo de vida](03-modelo-de-datos.md#ciclo-de-vida-del-pedido); una transición inválida responde 409.
- Al cancelar se repone el stock.

### RF-15 · Administrador inicial
- Al arrancar, si no existe ningún `ADMIN` y están definidas `ADMIN_EMAIL` y `ADMIN_PASSWORD`, se crea la cuenta. Ninguna credencial se guarda en el repositorio.
- Si ese email ya pertenece a un cliente, no se le cambia el rol.

## Chatbot

### RF-16 · Buscar y recomendar libros
Como visitante quiero describir lo que busco y recibir sugerencias.
- Cuando pregunto por un tema, autor o presupuesto, entonces el asistente consulta el catálogo y solo menciona libros habilitados que existen, con su precio y disponibilidad actuales.
- Si no encuentra nada, lo dice y no inventa títulos.

### RF-17 · Ayuda de uso
- Cuando pregunto cómo registrarme, comprar, pagar o cancelar, entonces la respuesta coincide con las reglas de este spec.
- Ante temas ajenos a la tienda, el asistente indica que no puede ayudar con eso.

### RF-18 · Consultar mis pedidos
- Dado que inicié sesión, cuando pregunto por mis pedidos, entonces veo estado, total y libros de mis propios pedidos.
- Sin sesión, el asistente me invita a iniciarla.
- Nunca puedo obtener pedidos de otra persona, sea cual sea el texto que escriba.
- El asistente no crea, paga, cancela ni modifica nada.
