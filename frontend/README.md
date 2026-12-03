# Frontend (Angular 22)

Tienda y panel de administración. Ver la [especificación](../docs/spec/05-frontend.md).

## Requisitos
Node `^22.22.3`, `^24.15.0` o `>=26`. La versión usada está en `.nvmrc` (`nvm use`).

## Comandos
```bash
npm ci
npm start                  # http://localhost:4200, con proxy /api → http://localhost:8080
npm test -- --watch=false  # pruebas (Vitest)
npm run build              # build de producción en dist/
```

El backend debe estar en marcha en el puerto 8080.
