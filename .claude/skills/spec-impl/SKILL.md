---
name: spec-impl
description: Redacta el spec de implementación de un hito de bookstore y, tras la aprobación del usuario, lo programa con pruebas.
argument-hint: "<hito, p. ej. M5.1>"
disable-model-invocation: true
---

# Spec e implementación de un hito

Hito pedido: $ARGUMENTS

Sigue los pasos en orden.

## 1. Hito
- Si no se indicó ninguno, toma el primero pendiente de `docs/spec/07-plan-de-implementacion.md`.
- Si no existe en el plan o ya está completo, avísalo y detente.
- Si depende de tareas pendientes, inclúyelas en el spec o señálalo.

## 2. Contexto
- Lee las partes relevantes de `docs/spec/` (es la fuente de verdad) y el código existente.
- Consulta con `ctx7` la documentación actual de las librerías que vayas a usar.

## 3. Rama
- Parte de `main` actualizado y sin cambios locales. Si hay cambios sin commit, avisa y detente.
- Crea `feat/<hito>-<tema>`.

## 4. Spec
Escribe `docs/spec/implementacion/<hito>-<tema>.md` con:
- Objetivo y requisitos que cubre (RF/RNF)
- Fuera de alcance
- Diseño
- Archivos a crear o modificar
- Tareas con casillas
- Criterios de aceptación
- Pruebas
- Dudas abiertas

Enlaza a los specs existentes en lugar de duplicarlos.

## 5. Pausa obligatoria
Resume el spec y las dudas abiertas, y **detente**. No toques código hasta que el usuario lo apruebe de forma explícita.

## 6. Implementación
- Sigue las tareas del spec y márcalas al completarlas.
- Añade pruebas y ejecútalas:
  - Backend: `cd backend && ./mvnw -B verify` (requiere Docker).
  - Frontend: los scripts que defina su `package.json`.

## 7. Cierre
- Actualiza el plan por hitos, el README y los specs afectados.
- Informa los resultados reales, incluidas las pruebas que no se pudieron correr.

## 8. Git
- No hagas commit, push ni PR sin que el usuario lo pida. Nunca fusiones.
- Commits y PR sin `Co-Authored-By` ni marca de Claude.
