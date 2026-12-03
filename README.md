# Vendo Fácil

App Android (SaaS multi-tenant) para negocios pequeños: el **dueño** vende con un toque, agenda citas y administra clientes, membresías, puntos y promociones; sus **clientes** reservan desde su propio teléfono, ven su membresía y reciben notificaciones. Los datos viven en Supabase y la suscripción del dueño se cobra con Stripe ($199 MXN al mes, 7 días gratis la primera vez).

Kotlin · Jetpack Compose (Material 3) · MVVM (ViewModel + StateFlow) · Room · WorkManager · Koin · Credential Manager · Firebase Cloud Messaging · Supabase · Stripe.

## Qué hay en este repositorio

```
app/                 App Android (un solo módulo)
  src/main/java/com/vendofacil/app/
    core/            Reglas de negocio en Kotlin puro, con pruebas (dinero, día comercial, estadísticas,
                     existencias, horarios, contraste de colores, CSV)
    data/local       Room: fuente de verdad de la interfaz y cola de cambios pendientes (outbox)
    data/remote      Cliente HTTP de Supabase (Auth, RPC, Storage, Functions) y DTO
    data/sync        Motor de sincronización, WorkManager y monitor de red
    data/repo        Repositorios: catálogo, ventas, ajustes, acceso, sesión, dueño, cliente, avisos
    data/session     Sesión cifrada y marcas de primera vez (tutorial)
    push/            Notificaciones push (FCM) y canales de Android
    ui/              Pantallas en Compose (dueño y cliente), tema y componentes
  schemas/           Esquemas de Room para las migraciones automáticas (no borrar)
  src/test/          Pruebas de core/
backend/
  02_tables.sql      Tablas, RLS e índices de Supabase
  03_functions.sql   Funciones RPC
  functions/         Edge Functions: stripe-billing, stripe-webhook y compartidas
tools/strings_src.py Fuente de todos los textos (español e inglés)
DESIGN.md            Sistema de diseño (colores, tipografía, componentes)
```

## Funciones

**Dueño:** ventas con un toque y sin internet, catálogo de productos y servicios con fotos, existencias, agenda con estados de cita (se actualiza sola cada 15 s y al agendar), clientes con código de invitación, planes de membresía, puntos y visitas, personal, promociones por notificación, marca del negocio (nombre, logotipo, colores), horario, reservas en línea, historial, estadísticas, exportar a CSV y suscripción con Stripe.

**Cliente:** unirse a uno o varios negocios por código o directorio, reservar (servicio, profesional y horario), ver sus citas, membresía, visitas y puntos, y recibir confirmaciones, recordatorios (24 h y 1 h antes) y promociones.

**Ambos:** inicio de sesión con Google, la misma cuenta sirve como dueño y como cliente, **Avisos recibidos** (historial de notificaciones de los últimos 90 días, aunque no hayan llegado al teléfono), español e inglés, tema claro y oscuro. El tutorial se muestra solo la primera vez.

## Abrirlo en Android Studio

1. Abre esta carpeta con **File → Open** y acepta lo que pida instalar.
2. En `gradle.properties` revisa `vendo.applicationId`, `vendo.supabaseUrl` y `vendo.supabasePublishableKey` (son valores públicos).
3. Copia tu `google-services.json` de Firebase dentro de `app/`. **No se sube al repositorio.**
4. En `local.properties` (tampoco se sube) agrega el ID de cliente web de Google:
   ```
   googleWebClientId=TU_ID.apps.googleusercontent.com
   ```
5. Registra el SHA-1 de tu firma (`./gradlew signingReport`) como cliente Android en Google Cloud y agrégalo en Supabase → Authentication → Providers → Google.
6. Conecta un teléfono o emulador con Google Play y pulsa **Run ▶**.

## Backend (Supabase)

- Las tablas y funciones están en `backend/*.sql`; los cambios posteriores se aplicaron como migraciones (`saas_01` … `saas_07`).
- Edge Functions: `stripe-billing` (requiere sesión) y `stripe-webhook` (sin JWT; verifica la firma de Stripe).
- Único secreto necesario para pagos: `STRIPE_SECRET_KEY` en **Edge Functions → Secrets** (`sk_test_…` para pruebas, `sk_live_…` para cobrar). La primera vez se crean solos en Stripe el producto, el precio, el webhook y el portal de facturación. Opcionales: `STRIPE_TRIAL_DAYS`, `STRIPE_PRICE_CENTS`, `STRIPE_RETURN_URL`.
- Página de regreso del pago: `pago-listo.html` (publicada en GitHub Pages).

## Textos e idiomas

Todos los textos están en `app/src/main/res/values/strings.xml` (español) y `values-en/strings.xml` (inglés), generados desde `tools/strings_src.py`. Para cambiar uno, edítalo ahí y ejecuta `python3 tools/strings_src.py`.

## Pruebas

`app/src/test` tiene las pruebas de `core/`. En Android Studio: clic derecho en `app/src/test` → **Run tests**.

## Seguridad

Nunca se suben `google-services.json`, `local.properties`, llaves de firma ni secretos de Supabase o Stripe (ver `.gitignore`). Los secretos del servidor viven solo en Supabase.
