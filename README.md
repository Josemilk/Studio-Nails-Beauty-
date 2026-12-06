# Studio Nails & Beauty

Aplicación de citas y billetera para un estudio de uñas.

## Cómo funciona la agenda a distancia

- El teléfono de la **manicura** es la base de datos (SQLite).
- Al instalarse como manicura se crea un `studioId` único y un código para clientas.
- La clienta vincula ese código una vez.
- Citas y cancelaciones viajan por internet (MQTT TLS) aunque cada una use **datos móviles** y no compartan Wi‑Fi.
- Un relay público solo **reenvía** mensajes; no guarda la agenda ni el saldo.
- La manicura confirma cada operación; la clienta ve la libreta sincronizada.

La billetera por QR de cobro/recarga en LAN sigue necesitando la misma Wi‑Fi para el servidor local del teléfono. La agenda no.

## Firma

- SHA-1: `5A:40:EB:75:3A:08:F6:3B:C7:7E:6A:38:5F:EE:F3:96:5D:42:8C:73`
- SHA-256: `13:1A:C8:4A:42:40:B0:AD:92:1C:A7:00:F0:DB:D9:98:4B:75:54:FB:99:F4:0F:96:C9:7F:08:E9:5C:AC:95:2A`

Código en [`android/`](android/). Compilar: Actions → Android → Run workflow.
