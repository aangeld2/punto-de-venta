# Vendo Fácil — sistema visual

App Android (Jetpack Compose, Material 3) con dos roles: dueño de negocio y cliente. Es una herramienta de trabajo: Material 3 define la estructura, la navegación y los componentes. La personalidad está en el color, en las cifras claras y en un movimiento preciso.

## Color

Paleta "Rosa". Las semillas están en `res/values/colors.xml`:

| Semilla | Valor | Uso |
|---|---|---|
| Principal | `#DB2777` (rosa clásico) | "Vendido", botones, selección, cifras clave, ventas en la gráfica |
| Secundario | `#6E6168` (gris rosado) | Contenedores suaves: hoy en la semana, avisos informativos, "en curso" |
| Terciario | `#1F7A4D` (verde) | Lo que va bien: atendida, vigente, abierto, ganancia, confirmaciones |
| Neutro | `#F7F6F7` | Grises muy claros; tarjetas blancas encima |

Cómo se genera el esquema:
- El esquema M3 completo sale de `core/Tonal.kt`, con el contraste comprobado en claro y en oscuro.
- Contraste del rosa: con texto blanco da 4.6:1 y sobre tarjeta blanca 4.6:1.
- Los contenedores tienen la croma limitada: el principal hasta 30 y el secundario y el terciario hasta 20 o 24.
- Cada negocio puede elegir entre 8 colores clásicos (rosa, azul, verde azulado, índigo, morado, rojo, naranja y gris oscuro); el verde sigue marcando lo que va bien.
- No se usan hex sueltos en las pantallas; los avisos usan `LocalExtendedColors` (warning).

## Tipografía

- Roboto del sistema en la escala M3, con cifras tabulares (`tnum`) en todos los estilos y títulos en SemiBold.
- `Emphasis.label` es la etiqueta de un dato, en minúsculas normales.
- `Emphasis.figure` es la cifra protagonista: displaySmall Bold.
- No hay etiquetas en mayúsculas.

## Forma

- Esquinas de 8, 12, 16, 24 y 28 dp.
- Las tarjetas usan 24 dp. Píldoras, botones y chips son redondos completos.

## Componentes (`ui/components/Kit.kt`)

- `Panel`: tarjeta base. En claro es blanca sobre el fondo gris; en oscuro, un tono más claro que el fondo. No lleva borde ni sombra.
- `SoftDivider`: separador fino.
- `Label` y `Figure`: etiqueta de un dato, y dato con su cifra grande.
- `IconBadge`: ícono en un círculo tonal. Con `pop` aparece una sola vez para confirmar algo.
- `ProgressDots`: avance en puntos (visitas usadas, últimas visitas).
- `DateBlock` y `LeadCard`: tarjeta con la fecha o la hora a la izquierda, para citas y promociones.
- `pressClick`: respuesta de presión para todo lo que se toca.

## Movimiento

- Curvas en `Motion`: `EaseOut` (0.23, 1, 0.32, 1) y `EaseInOut` (0.77, 0, 0.175, 1). Nunca ease-in.
- Presión: escala 0.97 en 140 ms.
- Navegación en eje X: entrada de 240 ms y salida de 180 ms. El cambio de pestaña es un fundido de 120 ms.
- Confirmación: `IconBadge` con `pop` crece de 0.85× a su tamaño y se hace visible en 200 ms, con vibración.
  - Se usa al registrar una visita, al confirmar una reserva y al abrir el inicio de sesión.
- Vender se toca cientos de veces al día, así que solo lleva presión y vibración.
- Si el sistema tiene las animaciones apagadas (`Motion.reduced()`), solo hay fundidos.

## Reglas

- Objetivos táctiles de 48 dp como mínimo.
- El estado siempre va con texto, no solo con color.
- Las cargas usan siluetas con brillo (compose-shimmer). No llevan brillo si las animaciones están apagadas.
- Las gráficas usan Vico (`compose-m3`) con los roles del tema.
- Los estados vacíos llevan ícono, título que explica qué va ahí y la acción para empezar.
- No se inventan recompensas ni datos comerciales.
