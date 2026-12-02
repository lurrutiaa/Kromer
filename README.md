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

## APKs automáticas

El workflow [`.github/workflows/android-apk.yml`](.github/workflows/android-apk.yml) se ejecuta al subir cambios a `Dev` o `main`:

| Rama | Resultado | Dónde descargar |
| --- | --- | --- |
| `Dev` | APK de depuración para pruebas | Artefactos de la ejecución en **Actions** (30 días). |
| `main` | APK release firmada, con versión de compilación incremental | **Releases**, como `Klazz.apk`; también queda en Actions. |

Al integrar `Dev` en `main`, el push resultante publica una nueva Release titulada **Klazz**, con sus notas generadas a partir de los cambios. También se puede ejecutar el workflow manualmente desde Actions. La rama se llama `Dev`, con mayúscula inicial.

### Configuración de firma para `main`

La clave de firma generada para este proyecto está en `private/Kromer-release.jks` y sus datos de acceso están en `private/release-signing.txt`. La carpeta `private/` está ignorada por Git. Guarda una copia segura de ambos archivos: las futuras APK release deben usar la misma clave para instalarse como actualización.

Antes de publicar en `main`, crea estos secretos en **Settings → Secrets and variables → Actions → New repository secret**:

| Secreto | Valor |
| --- | --- |
| `KROMER_SIGNING_KEY_BASE64` | Contenido completo del archivo `.jks` codificado en Base64. |
| `KROMER_SIGNING_STORE_PASSWORD` | Contraseña del almacén, indicada en `private/release-signing.txt`. |
| `KROMER_SIGNING_KEY_ALIAS` | Alias indicado en `private/release-signing.txt`. |
| `KROMER_SIGNING_KEY_PASSWORD` | Contraseña de la clave, indicada en `private/release-signing.txt`. |

En PowerShell, desde la raíz del proyecto, este comando copia el Base64 de la clave al portapapeles para pegarlo como primer secreto sin mostrarlo en la terminal:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\private\Kromer-release.jks))) | Set-Clipboard
```

El workflow detiene la publicación si falta un secreto o si la APK no supera la verificación de firma. Las APK de `Dev` usan firma de depuración; para pasar de una APK de depuración instalada a la primera release, crea un respaldo de tus datos, desinstala la versión de depuración, instala la release y restaura el respaldo. Después, las futuras releases se actualizarán sin reinstalar mientras se conserve la misma clave.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| `app/` | Aplicación Android, datos locales e interfaz. |
| `server/` | API y configuración de contenedores para respaldos. |
| `design-reference/` | Referencias visuales del proyecto. |

La configuración de despliegue del servidor se documenta en [`server/README.md`](server/README.md). Los archivos de entorno, claves, bases de datos locales y APK generados deben permanecer fuera del control de versiones.

## Estado del proyecto

Kromer no importa hojas de cálculo ni sincroniza movimientos directamente con bancos. Las compras detectadas en mensajes se revisan antes de incorporarlas al historial.
