# Punto de venta

Sistema de punto de venta con backend en **Strapi** (CMS headless de Node.js) y frontend web.

## Tecnologías

- **Backend:** Strapi 5 con base de datos SQLite.
- **Frontend:** Ionic 8 + Angular 19 (TypeScript).

## Modelos del backend

- **Producto** y **Categoría**: catálogo de lo que se vende.
- **Venta** y **Detalles de venta**: cada venta con sus productos, cantidades e importes.
- **Sensor** y **Lectura**: registro de lecturas de sensores.

Strapi genera automáticamente la API REST de cada modelo y un panel de administración para capturar datos.

## Cómo correrlo

El código está en dos archivos comprimidos: `backend.zip` y `frontend.zip`.

1. Descomprime `backend.zip` y ejecuta:
   ```
   npm install
   npm run develop
   ```
   El panel de Strapi abre en `http://localhost:1337/admin`.
2. Descomprime `frontend.zip`, ejecuta `npm install` y luego `ionic serve`.

## Mejoras pendientes

- Subir el código descomprimido (sin `node_modules`) para que se pueda revisar directamente en GitHub.
