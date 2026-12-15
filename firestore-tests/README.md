# Pruebas de las reglas de Firestore

Comprueban, en un emulador local, que lo que hace la app esté permitido y que los ataques conocidos se rechacen.
No tocan el proyecto real de Firebase. Conviene correrlas antes de publicar cualquier cambio en `firestore.rules`.

1. Descargar el emulador de Firestore (la URL y su huella están en `downloadableEmulatorInfo.json` del repositorio `firebase/firebase-tools`).
2. Iniciarlo: `java -Duser.language=en -Duser.country=US -jar cloud-firestore-emulator.jar --host 127.0.0.1 --port 8085`
   (en inglés: con Windows en español el emulador falla al informar errores).
3. En esta carpeta: `npm install --no-save firebase @firebase/rules-unit-testing` y `node reglas.test.mjs ../firestore.rules`
