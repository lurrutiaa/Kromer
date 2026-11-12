# Kromer

Estoy haciendo Kromer para llevar el control de mi dinero desde el teléfono. La idea salió de mi presupuesto en Excel: quiero ver cuánto me queda, en qué estoy gastando y cuánto tengo comprometido para pagar cada mes.

Es una app Android hecha en **Java**, con **Room/SQLite** para guardar los datos en el dispositivo. Por ahora trabaja en **USD**.

## Qué tiene ahorita

- **Inicio:** dinero libre, ingresos, gastos, movimientos recientes, gráfico de gastos por categoría y tendencia de gastos. Puedo ver un mes o un año, hasta dos años hacia atrás.
- **Cuentas:** puedo agregar varias cuentas de ahorro o corrientes con nombre, banco y saldo inicial. El saldo que se muestra se estima con los movimientos que registre en cada cuenta. Desde aquí puedo abrir el historial de movimientos.
- **Nueva transacción:** el botón central abre el formulario para registrar gastos, ingresos o pagos de deudas. También puedo revisar compras que entran como borrador. Los ingresos de tipo salario tienen la opción de calcular descuentos de ley; los bonos no la usan.
- **Productos:** puedo agregar tarjetas y préstamos. En las tarjetas guardo el límite, saldo utilizado, tasa de interés anual, cargos, pago comprometido y diseño de la tarjeta. Al mantener presionada una tarjeta puedo editarla, registrar un pago real o eliminarla.
- **Ajustes:** tema oscuro, claro o según el sistema; respaldo cifrado y restauración; valores predeterminados, alertas de presupuesto y controles para mensajes bancarios.

El **pago mínimo de las tarjetas es una estimación**. Suma una porción de capital, intereses, IVA estimado sobre los intereses, comisiones/seguros, cuotas y mora. Si pongo el interés del estado de cuenta, la app usa ese valor. Si no, lo aproxima con el saldo y la tasa anual. El banco puede calcularlo de otra forma según los saldos diarios y las condiciones de la tarjeta. El dinero que planeo abonar y el pago que realmente hice se registran por separado.

## Cómo correrlo

1. Instala Android Studio y el SDK de Android.
2. Abre la carpeta del proyecto en Android Studio y deja que Gradle sincronice.
3. Selecciona un emulador o conecta tu teléfono Android y ejecuta `app`.

Para generar un APK de prueba desde la terminal:

```powershell
.\gradlew.bat assembleDebug
```

Queda en `app/build/outputs/apk/debug/app-debug.apk`. Es un APK **debug**, pensado para probar la app. `local.properties` se genera en tu computadora con la ubicación de tu SDK y no va en el repositorio.

## Lo que falta

Todavía no lee SMS automáticamente ni importa el Excel. Sí puedo pegar o compartir manualmente el texto de un aviso bancario para crear un movimiento pendiente de revisión. Tampoco hay sincronización con bancos ni conciliación automática con el estado de cuenta.

`design-reference/` guarda las pantallas de Stitch que usé como referencia visual. Los recursos que usa la app están dentro de `app/src/main/res/`.
