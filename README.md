# Vendo Fácil — app Android (fase 1)

Punto de venta para negocios pequeños: un toque por venta, sin internet, con respaldo en la nube y suscripción mensual por Google Play.
Kotlin · Jetpack Compose · MVVM (ViewModel + StateFlow) · Room · WorkManager · Koin · Credential Manager · Play Billing 8.
Usa el backend de Supabase `pos_mensual` que ya está desplegado.

## Abrirlo por primera vez

1. Instala **Android Studio** (la versión estable más reciente) y abre esta carpeta con **File → Open**. Android Studio descarga Gradle 9.6 y el SDK que falte; acepta lo que te pida instalar (incluido el **SDK 37**).
2. **Nombre del paquete:** en `gradle.properties`, cambia `vendo.applicationId=com.CAMBIA.ESTO` por el paquete **exacto** que registraste en Firebase y en el secreto `PLAY_PACKAGE_NAME`.
3. **Firebase:** copia tu `google-services.json` (parte B de la guía) dentro de la carpeta `app/`. Sin ese archivo el proyecto no compila.
4. **ID de cliente web de Google:** crea (o abre) `local.properties` en la raíz y agrega:
   ```
   googleWebClientId=297648095697-geda1u9lm61qhoga6a3kq4g1ds4ga6ha.apps.googleusercontent.com
   ```
   Es el **ID de cliente web** de la parte A3 (no es secreto; el *secreto* nunca va en la app).
5. **Cliente Android de Google (parte A5 de la guía):** el inicio de sesión no funciona sin él.
   - En Android Studio: pestaña **Gradle** → `app` → **Tasks → android → signingReport** (o la terminal: `./gradlew signingReport`). Copia el **SHA1** de la variante `debug`.
   - Google Cloud → Google Auth Platform → **Clientes → Crear cliente → Android** → tu paquete + ese SHA-1.
   - Supabase → Authentication → Providers → Google: agrega ese ID de cliente Android en *Client IDs* después del web, separado por coma.
   - Cuando publiques, repite con el SHA-1 de **Play Console → Integridad de la app → Firma de apps**.
6. Conecta tu teléfono (o un emulador **con Google Play**) y pulsa **Run ▶**.

> La suscripción solo funciona con la app instalada desde Google Play (pista de **Pruebas internas**) y una cuenta de **prueba de licencias**; ver parte D de la guía. Mientras tanto la app arranca en modo de solo consulta.

Si Android Studio sugiere subir versiones de bibliotecas, acéptalo: el proyecto se escribió con las versiones estables de octubre de 2026 (plugin de Android 9.4, Kotlin 2.4.21, Compose BOM 2026.09.00).

## Cómo está hecho

```
core/          Reglas de negocio en Kotlin puro, probadas (dinero, día comercial, estadísticas, cuadrícula,
               acceso sin conexión, sincronización, horarios, contraste, CSV)
data/local     Room: única fuente de verdad de la interfaz; cola de cambios pendientes (outbox)
data/remote    Cliente HTTP del backend (Auth, RPC, Storage, Functions) — contrato en docs/API.md del backend
data/sync      Motor de sincronización, WorkManager, monitor de red
data/repo      Repositorios: catálogo, ventas, preferencias, acceso, sesión y cuenta
billing/       Google Play Billing 8
ui/            Pantallas en Compose, una actividad, Navigation Compose
```

- **Sin conexión primero:** cada venta y cada cambio se guarda en Room junto con su entrada en la cola, en una sola transacción; WorkManager la sube cuando hay internet (al cambiar algo y cada 15 minutos), en lotes idempotentes y con reintentos.
- **Conflictos:** gana el último cambio según el servidor; las ventas solo se agregan y una anulación siempre prevalece.
- **Acceso:** se guarda la última verificación de la suscripción y se permite vender sin conexión hasta 7 días (valor que da el servidor). Sin suscripción, la app queda en solo consulta y sigue respaldando lo pendiente.
- **Sesión:** cifrada con una llave del almacén de llaves de Android; al cerrar sesión se borran del teléfono los datos, las fotos y los trabajos.
- **Fotos:** cámara del sistema (no pide permiso de cámara) o selector de fotos (no pide permisos de almacenamiento); se recortan al centro, se reducen a 800 px y se comprimen.
- Se usa **Koin** (el documento permite "Hilt o Koin"): no necesita generación de código ni plugin, lo que evita incompatibilidades con el plugin de Android 9.

## Pruebas

`app/src/test` tiene las pruebas de `core/` (19 casos: montos, validaciones, día comercial con hora de corte y zonas horarias, rangos de fechas, estadísticas, cuadrícula, acceso sin conexión, sincronización, horarios, contraste y CSV). En Android Studio: clic derecho en `app/src/test` → **Run tests**.

## Textos, idiomas y tema

- **Todos los textos** están en `app/src/main/res/values/strings.xml` (español, idioma por defecto) y `app/src/main/res/values-en/strings.xml` (inglés). Ningún texto visible está escrito en el código.
- Los dos archivos se generan desde **`tools/strings_src.py`**, donde cada texto aparece junto a su traducción. Para cambiar o agregar uno, edítalo ahí y ejecuta `python3 tools/strings_src.py`: el script verifica que ambos idiomas tengan los mismos marcadores (`%1$s`, `%1$d`) y que el XML sea válido. (Si prefieres editar los XML a mano, también funciona, pero mantén los dos idiomas iguales.)
- **Idioma de la app:** Ajustes → Idioma (Idioma del sistema, Español o English). Usa las preferencias de idioma por app de Android; en Android 13+ también aparece en Ajustes del sistema → Apps → Vendo Fácil → Idioma. El servidor recibe el idioma para mandarte las notificaciones en ese idioma.
- **Colores:** `res/values/colors.xml` (claro) y `res/values-night/colors.xml` (oscuro). **Tema de ventana:** `res/values/themes.xml` (AppCompat DayNight). La marca del negocio (Mi negocio) reemplaza el color principal y el del botón Vendido si cumplen el contraste mínimo.

## Fase 2 (este código)

- **Existencias:** activa "Controlar existencias" en un producto y escribe cuántas tienes. Cada venta descuenta, anular devuelve, "Reabastecer" suma. Aviso de "Quedan N" con el umbral que elijas y "Agotado" (pide confirmación antes de vender). Funciona sin conexión y entre varios teléfonos sin que se pisen las cuentas.
- **Mi negocio (RF-NEG):** nombre comercial, logotipo con encuadre, paletas sugeridas o colores propios con aviso de contraste y vista previa, restablecer; horario de atención por día (hasta 3 turnos, copiar a otros días, zona horaria) y "Abierto/Cerrado" en Ventas; filtro de productos y servicios; lista de precios para compartir como imagen o texto.
- **Notificaciones push (RF-NOT):** permiso pedido en contexto (Android 13+), registro del teléfono al entrar, al abrir y al renovarse el token, baja al cerrar sesión o eliminar la cuenta, canales de Android, preferencias por tipo y hora del resumen, apertura de la pantalla indicada.
- **Ayuda (RF-AYU):** tutorial de 3 pantallas la primera vez y preguntas frecuentes con contacto.
- **Otros:** exportar productos y ventas a CSV (RF-CTA-07), encuadre manual de las fotos (RF-PRO-05), licencias de código abierto (RF-CFG-13), accesos en Ajustes (RF-CFG-07).
- La base local pasa a la **versión 2** con una migración automática de Room (`AutoMigration(1 → 2)` a partir de `app/schemas/.../1.json`): tus datos de prueba se conservan. No borres la carpeta `app/schemas`.

## Qué probar después de compilar

1. Ajustes → Idioma → English: toda la app cambia, incluidos los nombres de los canales de notificación.
2. Un producto con existencias en 3, vender 3 veces (aparece "Quedan…" y luego "Agotado"), anular una venta (vuelve a 1), "Reabastecer".
3. Mi negocio: elegir una paleta, poner logotipo, guardar; Ventas muestra el logotipo, el nombre y los colores.
4. Horario: definir hoy con un turno que incluya la hora actual → Ventas muestra "Abierto".
5. Notificaciones: activar el resumen diario (en Android 13+ pide permiso).
6. Ajustes → Exportar mis datos (CSV) → abrir en Hojas de cálculo.

Requisitos del documento cubiertos: los 166 Esenciales, Importantes y solicitados, más el filtro de productos y servicios (RF-NEG-12) y la función nueva de existencias.
