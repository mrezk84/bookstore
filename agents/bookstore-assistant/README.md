# Agente del chat

`agent.md` (modelo, herramientas y prompt de sistema) y `environment.yaml`. Diseño en [08 · Chatbot](../../docs/spec/08-chatbot.md).

## Publicar
Requiere la CLI `ant` y una cuenta de la consola de Anthropic. Desde la raíz del repositorio:

```bash
ant auth login
ant apply --dry-run agents/bookstore-assistant/agent.md agents/bookstore-assistant/environment.yaml
ant apply agents/bookstore-assistant/agent.md agents/bookstore-assistant/environment.yaml
```

`ant apply` guarda los ids en `claude-lock.json` (súbelo al repositorio). Cópialos en `CHAT_AGENT_ID` y `CHAT_ENVIRONMENT_ID`, define `ANTHROPIC_API_KEY` y `CHAT_ENABLED=true` en la configuración local del backend. Fija además un límite de gasto del workspace en la consola.

Para cambiar el modelo o el prompt, edita `agent.md` y vuelve a ejecutar `ant apply`.
