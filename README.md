# Kromer

Estoy haciendo Kromer para llevar el control de mi dinero desde el teléfono. La idea salió de mi presupuesto en Excel: quiero ver cuánto me queda, en qué estoy gastando y cuánto tengo comprometido para pagar cada mes.

Es una app Android hecha en **Java**, con **Room/SQLite** para guardar los datos en el dispositivo. Por ahora trabaja en **USD**.

## Qué tiene ahorita

- **Inicio:** balance disponible que suma los saldos iniciales de las cuentas y los movimientos confirmados, ingresos y gastos del período, movimientos recientes, gráfico de gastos por categoría y tendencia de gastos. Puedo filtrar por mes actual, mes anterior o un rango personalizado de fechas.
- **Cuentas:** puedo agregar varias cuentas de ahorro o corrientes con nombre, banco y saldo inicial. El saldo que se muestra se estima con los movimientos que registre en cada cuenta. Desde aquí puedo abrir el historial de movimientos.
- **Nueva transacción:** el botón central abre el formulario para registrar gastos, ingresos o pagos de deudas, con nota adicional opcional que aparece en el detalle del movimiento. Las compras bancarias pendientes están en un apartado desplegable de Movimientos. Los ingresos de tipo salario tienen la opción de calcular descuentos de ley; los bonos no la usan.
- **Productos:** puedo agregar tarjetas y préstamos. En las tarjetas guardo el límite, saldo utilizado, tasa de interés anual, pago comprometido y diseño. Al tocar una tarjeta veo sus datos y puedo editarla, registrar un pago real, añadir un extra-financiamiento o eliminarla. Los préstamos guardan banco, monto, tasa anual, plazo y pago mensual. Los extra-financiamientos se registran como deudas separadas, con la tasa de la tarjeta como estimación.
- **Estrategias de deuda:** avalancha ordena por mayor tasa anual, bola de nieve por menor saldo y liberar cuota por el menor plazo aproximado. Elijo 6, 12 o 24 meses; la app calcula pagos sugeridos y los limita al 50% del salario mensual configurado. Lo comprometido a pagar no altera el cálculo.
- **Ajustes:** Perfil permite crear una cuenta opcional para guardar y restaurar respaldos cifrados en el servidor Oracle. La app sigue funcionando sin cuenta. El selector incluye Kromer, Rey Helado y Pixies, además de salario mensual, valores predeterminados, alertas y detección opcional de compras por SMS. La búsqueda de mensajes permite elegir un período y las compras pendientes se pueden seleccionar y eliminar en grupo. Los recordatorios de tarjetas revisan el corte y el pago a las 8:00 y las 20:00 y agrupan los avisos en un máximo de dos notificaciones diarias.

La cuota mensual mostrada al editar un préstamo es una estimación con tasa fija; el banco puede calcularla de otra forma. El pago mensual acordado se registra por separado. En tarjetas, el dinero que planeo abonar y el pago que realmente hice también se registran por separado.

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

Todavía no importa el Excel. También puedo pegar o compartir manualmente el texto de un aviso bancario para crear un movimiento pendiente de revisión. No hay sincronización con bancos ni conciliación automática con el estado de cuenta.

`design-reference/` guarda las pantallas de Stitch que usé como referencia visual. Los recursos que usa la app están dentro de `app/src/main/res/`.
