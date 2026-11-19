# API de respaldos

Este directorio contiene la API de respaldos de Kromer y su base de datos PostgreSQL. La aplicación Android funciona sin este servicio; se necesita una cuenta únicamente para guardar o restaurar respaldos remotos.

## Componentes

- `api/`: servicio FastAPI para registro, inicio de sesión y almacenamiento de respaldos cifrados.
- `docker-compose.yml`: API y PostgreSQL con almacenamiento persistente.
- `Caddyfile`: ejemplo de proxy inverso con HTTPS. Antes de usarlo en otro entorno, sustituir sus valores específicos del despliegue.

Las contraseñas de las cuentas se almacenan como hashes Argon2id. La aplicación cifra cada respaldo con AES-256-GCM antes de enviarlo; la API almacena el archivo cifrado. El secreto de respaldo y la sesión se protegen en el teléfono con Android Keystore.

## Despliegue

1. Instalar Docker Engine y Docker Compose en el servidor.
2. Copiar `server/` al servidor y crear un archivo `.env` a partir de `.env.example` con una contraseña aleatoria para PostgreSQL. No subir `.env` al repositorio.
3. Desde `server/`, ejecutar `docker compose up -d --build`.
4. Configurar un proxy inverso HTTPS hacia la API, adaptar el cliente Android a la dirección del servicio y verificar la conectividad antes de usar respaldos.

La API se publica solo en la interfaz local del servidor y PostgreSQL permanece en la red privada de Compose. No es necesario exponer el puerto de la base de datos a Internet.

## Operación

- El volumen de PostgreSQL es persistente. Programar copias de la base de datos o del volumen: los respaldos guardados por la aplicación también dependen de este almacenamiento.
- El servidor conserva los 20 respaldos más recientes de cada cuenta. Cada archivo cifrado puede ocupar hasta 25 MB.
- Una actualización mayor de PostgreSQL requiere una migración de datos; cambiar solo la etiqueta de la imagen no migra el volumen existente.
- Al cerrar sesión, el token y el secreto de respaldo se eliminan del almacenamiento local de la aplicación. Un respaldo creado con una contraseña anterior puede requerir esa contraseña al restaurarse.
