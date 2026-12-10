# DIANA 1.8

Aplicación Android independiente basada directamente en el código de DIANA 1.6.

## Cambios de DIANA 1.8
- Conserva las pantallas, rondas, controles y datos de DIANA 1.6.
- Permite hacer una fotografía de cada participante desde la cámara del teléfono.
- Permite elegir una imagen desde la galería.
- Permite cambiar o quitar la fotografía.
- Reduce las imágenes a un máximo de 720 px y las guarda localmente en el dispositivo.
- Las fotos aparecen en la lista de participantes y junto al participante activo.
- No se suben fotografías a servidores ni se comparten automáticamente.

## Cámara y privacidad
La cámara se solicita solo cuando el usuario pulsa «Hacer foto». Si se deniega el permiso, se puede seleccionar una imagen de la galería. Las fotografías se guardan en el almacenamiento local de la aplicación mediante los datos locales de DIANA.

- Identificador: `com.breyde.diana`
- Versión: `1.8` (versionCode 9)
- Android mínimo: API 23
- Base: commit DIANA 1.6 `c016fe573a62979abf8a8dd61d3fe1aa6792263f`

La rama de trabajo es independiente. No modifica la versión DIANA 1.6 original ni otras aplicaciones del repositorio.
