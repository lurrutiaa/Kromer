# Contribuir a Klazz

Esta guía reúne la información técnica para trabajar en el proyecto. La aplicación Android puede ejecutarse sin levantar la API de respaldos.

## Preparar el entorno

1. Instala Android Studio y el SDK de Android.
2. Abre la raíz del repositorio y espera a que Gradle sincronice el proyecto.
3. Selecciona un dispositivo o emulador con Android 8.0 (API 26) o superior y ejecuta `app`.

La aplicación usa Java 17, AndroidX y Room/SQLite. Para generar una APK de depuración desde la raíz:

```powershell
.\gradlew.bat :app:assembleDebug
```

El resultado queda en `app/build/outputs/apk/debug/app-debug.apk`. El archivo `local.properties` contiene la ubicación del SDK en cada equipo y no debe subirse al repositorio.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `app/` | Aplicación Android, interfaz y almacenamiento local. |
| `server/` | API de respaldos y configuración de contenedores. |
| `design-reference/` | Referencias y recursos de diseño. |
| `.github/workflows/` | Compilación y publicación automáticas. |

La API de respaldos está hecha con FastAPI y PostgreSQL. Consulta [`server/README.md`](server/README.md) para su configuración. Las cuentas usan hashes Argon2id y la app cifra los respaldos antes de enviarlos.

## Flujo de cambios y versiones

Trabaja en la rama `Dev` y abre una solicitud de integración hacia `main` cuando el cambio esté listo. Un push a `Dev` genera una APK de depuración en los artefactos de Actions. Un push a `main` genera una APK firmada y crea una Release con la etiqueta `v0.1.N` y el título `Klazz v0.1.N`, donde `N` es el número de ejecución del workflow. La APK publicada se llama `Klazz.apk`.

El nombre de versión de la app usa el mismo número de ejecución. En compilaciones locales, la versión predeterminada es `0.1.0`.

La publicación desde `main` requiere estos secretos del repositorio:

| Secreto | Contenido |
| --- | --- |
| `KROMER_SIGNING_KEY_BASE64` | Almacén de firma codificado en Base64. |
| `KROMER_SIGNING_STORE_PASSWORD` | Contraseña del almacén. |
| `KROMER_SIGNING_KEY_ALIAS` | Alias de la clave. |
| `KROMER_SIGNING_KEY_PASSWORD` | Contraseña de la clave. |

La clave de firma y sus contraseñas deben guardarse fuera del repositorio. Conserva una copia segura de la clave: futuras APK firmadas con otra clave no podrán actualizar directamente las instalaciones existentes. El workflow verifica la firma antes de publicar.

## Antes de enviar un cambio

- Comprueba que el proyecto compile y prueba los flujos de la app que modificaste.
- Mantén fuera del control de versiones claves, contraseñas, archivos `.env`, bases de datos locales y APK generadas.
- Describe qué cambió y cómo lo verificaste al abrir la solicitud de integración.
