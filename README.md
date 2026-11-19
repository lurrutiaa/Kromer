# Kromer

Kromer es una aplicación Android para registrar movimientos, consultar saldos y planificar el pago de deudas. Los datos financieros se almacenan en el dispositivo con Room/SQLite. La aplicación puede usarse sin crear una cuenta y, por ahora, trabaja en USD.

## Funcionalidades

- **Inicio:** balance disponible, ingresos, gastos, movimientos recientes y gráficos de tendencia y gastos por categoría. Permite consultar el mes actual, el anterior o un rango de fechas personalizado.
- **Cuentas:** cuentas de ahorro y corrientes con saldo estimado a partir del saldo inicial y los movimientos registrados. Muestra los últimos movimientos y permite abrir el historial completo.
- **Movimientos:** registro de ingresos, gastos y pagos de deuda, con categoría, cuenta o tarjeta y una nota opcional. Las compras detectadas por SMS quedan en una sección separada hasta que se confirmen o descarten.
- **Productos:** tarjetas de crédito, préstamos y extra-financiamientos. Cada tarjeta muestra saldo utilizado, pago comprometido, tasa de interés y fecha límite de pago calculada desde el corte.
- **Estrategias de liquidación:** avalancha, bola de nieve y liberar cuota. Calcula pagos sugeridos para objetivos de 6, 12 o 24 meses y, si hay un salario configurado, aplica un límite mensual del 50 % de ese salario.
- **Ajustes:** apariencia, paletas Kromer, Rey Helado y Pixies, salario mensual, presupuestos, recordatorios de tarjetas y detección opcional de compras por SMS.
- **Respaldos:** una cuenta opcional permite guardar y restaurar copias cifradas mediante la API del proyecto. El uso diario de la aplicación no requiere iniciar sesión.

Los pagos sugeridos, cuotas e intereses son estimaciones basadas en los datos registrados. Pueden diferir de los importes calculados por cada entidad financiera. El pago comprometido de una tarjeta es una referencia personal y no modifica el cálculo de las estrategias.

## Tecnologías

- Aplicación Android en Java 17, con AndroidX y Room/SQLite.
- Gradle Wrapper y Android Gradle Plugin para la compilación.
- API de respaldos en FastAPI con PostgreSQL y Docker Compose. La contraseña de la cuenta se almacena como hash Argon2id; los respaldos se cifran en el dispositivo antes de enviarse.

## Ejecutar la aplicación

1. Instalar Android Studio y el SDK de Android.
2. Abrir la raíz del repositorio como proyecto y esperar a que termine la sincronización de Gradle.
3. Seleccionar un dispositivo Android o un emulador y ejecutar la configuración `app`.

La aplicación requiere Android 8.0 (API 26) o superior. Para generar un APK de depuración desde la raíz del proyecto:

```powershell
.\gradlew.bat assembleDebug
```

El archivo generado queda en `app/build/outputs/apk/debug/app-debug.apk`. `local.properties` contiene la ruta local del SDK y no debe añadirse al repositorio.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| `app/` | Aplicación Android, datos locales e interfaz. |
| `server/` | API y configuración de contenedores para respaldos. |
| `design-reference/` | Referencias visuales del proyecto. |

La configuración de despliegue del servidor se documenta en [`server/README.md`](server/README.md). Los archivos de entorno, claves, bases de datos locales y APK generados deben permanecer fuera del control de versiones.

## Estado del proyecto

Kromer no importa hojas de cálculo ni sincroniza movimientos directamente con bancos. Las compras detectadas en mensajes se revisan antes de incorporarlas al historial.
