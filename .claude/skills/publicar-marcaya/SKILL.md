---
name: publicar-marcaya
description: Publica una nueva versión de Marcaya (com.juanreyna.registrotiempo) en la prueba cerrada «Alpha» de Google Play, o la pasa a producción. Úsalo cuando el usuario pida subir, publicar o mandar a revisión una versión nueva de Marcaya, generar el AAB o APK firmado, subirla a testers o a Play Console, o preparar una versión con reglas de Firestore nuevas.
---

# Publicar Marcaya en Google Play (prueba cerrada y producción)

Todo en **español**. Sigue los pasos en orden y no te saltes ninguna confirmación.

## Autor y proyecto

- **Autor y desarrollador:** Juan Abel Reyna Gonzales, Ingeniero Industrial (Perú).
- **Contacto:** abel.reynago@gmail.com
- **GitHub:** [abelreyna/marcaya](https://github.com/abelreyna/marcaya) · páginas legales en https://abelreyna.github.io/marcaya/
- **App:** Marcaya: Control de Asistencia, paquete `com.juanreyna.registrotiempo`.
- **¿Quieres ser tester?** Únete a https://groups.google.com/g/marcaya-testers y después instala desde https://play.google.com/apps/testing/com.juanreyna.registrotiempo

## Datos privados

Los identificadores de Play Console (cuenta, app, canales), el proyecto de Firebase y las huellas de firma **no están en este repositorio**. Si existe `~/.claude/marcaya-datos-privados.md` (en la carpeta personal del autor, fuera del repositorio), léelo primero. Si no existe, pide los datos al autor y nunca los escribas en archivos del repositorio.

Canales de Play: la prueba cerrada se llama «Prueba cerrada - Alpha»; producción es «Producción». Las notas de versión van en `es-419`. La publicación gestionada está desactivada: lo que Google aprueba se publica solo.

## Reglas que nunca se rompen

- **Pedir el visto bueno del usuario, una cosa a la vez**, antes de: publicar reglas de Firestore, hacer push a GitHub, enviar a revisión en Play y cambiar países de producción.
- No escribir contraseñas ni datos bancarios. Si Google pide iniciar sesión, lo hace el usuario.
- Nunca subir a git: `app/google-services.json`, `keystore.properties`, `*.jks`, `*.keystore`, `local.properties`, ni la carpeta `docs/linkedin/` (material personal del autor).
- No subir el AAB a ningún sitio público (rama temporal, servidor, etc.) para que Play lo descargue.
- No cambiar ajustes de seguridad (exigir App Check, restringir claves de API) sin un sí explícito.

## Paso 1 — Número de versión

En `app/build.gradle.kts`, subir `versionCode` en 1 y `versionName` (ej. 1.0.5 → 1.0.6). Play rechaza un `versionCode` ya usado, **incluso si esa subida falló o se borró**. Actualizar también la versión en `CLAUDE.md` y en el README (insignia + sección «Novedades x.y.z»).

Historial: 2 = 1.0.0 · 3 = 1.0.1 · 4 = 1.0.2 · 5 = 1.0.3 · 6 = 1.0.4 (producción Perú) · 7 = 1.0.5 (Brasil).

## Paso 2 — Probar y compilar

```bash
cd <carpeta del repositorio>
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew.bat :app:testReleaseUnitTest :app:assembleRelease :app:bundleRelease
```

- Salidas: `app/build/outputs/bundle/release/app-release.aab` (el que va a Play) y `app/build/outputs/apk/release/app-release.apk` (para WhatsApp).
- Se firma solo con la clave de subida, si existe `keystore.properties` en la raíz.
- Comprobar versión y paquete:
  `"$(ls -d "$LOCALAPPDATA"/Android/Sdk/build-tools/* | tail -1)/aapt2.exe" dump badging app/build/outputs/apk/release/app-release.apk | head -1`
- `targetSdk` debe ser el que Google exija (hoy **36**). Con uno viejo Play rechaza la versión.
- Si hay textos nuevos con `tr("…")`, deben estar en `app/src/main/assets/i18n/{en,fr,pt}.json`.

## Paso 3 — Reglas de Firestore (solo si cambiaron)

Si la versión necesita reglas nuevas, **se publican antes** de que alguien use la versión, y deben seguir aceptando lo que hace la versión anterior (los testers tardan en actualizar).

1. Correr las pruebas en el emulador local (`firestore-tests/`, ver su README; puerto 8085, Java en inglés: `-Duser.language=en -Duser.country=US`). Deben salir 0 problemas.
2. Con el OK del usuario, abrir Firebase → Firestore → Reglas, comprobar que lo publicado es igual a `git show HEAD:firestore.rules` (comparar SHA-256 del texto del editor `.cm-content` → `cmView.view.state.doc`).
3. Aplicar solo las líneas cambiadas con `view.dispatch({changes: …})`, verificar que el SHA-256 del editor coincide con el archivo local (saltos de línea `\n`), pulsar **Publicar**, recargar y volver a comparar.

## Paso 4 — GitHub

Con el OK del usuario: commit en `main` (mensaje en español, terminado con la línea de coautoría) y `git push`. Conviene hacerlo antes de repartir la versión, porque la app enlaza a las páginas de `docs/` (privacidad, términos, eliminar cuenta).

## Paso 5 — Crear la versión en la prueba cerrada

1. Abrir la página de la prueba cerrada Alpha → **Crear versión**.
2. **El AAB lo sube el usuario.** El navegador integrado no lee archivos del PC y la otra herramienta solo acepta hasta 10 MB (el AAB pesa ~39 MB). Abrir el Explorador con el archivo seleccionado:
   `explorer.exe /select,"<carpeta del repositorio>\app\build\outputs\bundle\release\app-release.aab"`
   y pedirle que lo arrastre a «Arrastra aquí los app bundles». Mostrar el navegador con **Ctrl+Shift+B** si está oculto.
3. Si quedó un AAB anterior en el borrador, quitarlo.
4. Nombre de la versión: `<versionCode> (<versionName>)`, ej. `7 (1.0.5)`.
5. Notas entre etiquetas, máximo 500 caracteres, frases cortas con viñetas:
   ```
   <es-419>
   • Novedad 1.
   • Novedad 2.
   </es-419>
   ```
6. **Siguiente** → revisar avisos. Son normales y no bloquean: «faltan símbolos de depuración del código nativo» y avisos de tamaño de descarga.
7. **Guardar** → ir a Resumen de publicación → **Enviar cambios a revisión**, solo con el OK del usuario.

Qué esperar: comprobaciones rápidas (hasta ~15 min) y después la revisión de Google (de horas a 7 días). Mientras tanto los testers siguen con la versión anterior. Al aprobarse llega sola como actualización. Si algo sale mal antes de aprobarse: «Eliminar cambios».

## Paso 6 — Pasar a producción (cuando el usuario lo pida)

- En Probar y publicar → Producción → Crear versión → **«Añadir desde biblioteca»** con el mismo AAB ya aprobado (no hace falta volver a subirlo).
- Países: hoy **solo Perú**. Brasil se abre con la 1.0.5 (CPF, R$, Pix, hora por estado). **No abrir UE ni Reino Unido**: el rostro es obligatorio en Ingreso y Fin de descanso, y allí el consentimiento laboral para biometría no suele bastar.
- No crear una versión de producción nueva mientras otra está en revisión: mejor esperar o probarla primero en Alpha.

## Firma y huellas (si falla el inicio con Google o el mapa)

Google Play vuelve a firmar la app, así que la versión de Play usa otra clave que el APK compartido a mano. **Todas** las huellas de Play Console → Integridad de la app → Firma de aplicaciones (la clave en uso, la anterior y la de subida), más la de depuración, deben estar en Firebase (SHA-1 y SHA-256), en la clave de Google Maps y en App Check. Las huellas concretas están en el archivo de datos privados.

Síntomas de una huella faltante: «[16] Account reauth failed» al iniciar sesión, o el mapa de Zonas en blanco. App Check está en modo **Supervisión** (solo mide); no exigirlo mientras haya testers con APK instalado a mano.

## APK para WhatsApp (opcional)

Copiar `app-release.apk` a la carpeta Descargas como `Marcaya-<versión>.apk`. Avisar:
- Se envía como **Documento**, no por Galería.
- Quien tenga la app de Play debe desinstalarla antes (otra firma); sus datos están en Firebase y no se pierden.
- Quien la instale así no recibe actualizaciones de Play ni cuenta como tester.

## Lo que hay que saber de los testers

- Requisito de Google para cuentas personales: **12 testers inscritos durante 14 días seguidos** (ya cumplido; acceso a producción concedido el 2026-12-17).
- Cuenta la inscripción, no la versión: subir versiones nuevas no reinicia el conteo y desinstalar un rato no saca a nadie. Solo «Abandonar el programa» los saca.
- Para unirse: primero el grupo de Google, luego el enlace de prueba.
- La prueba cerrada tiene sus propios países (178, Brasil incluido), aparte de producción.

## Al terminar

Informar en español qué quedó hecho (versión y estado en Play, commit, reglas) y qué no se comprobó, por ejemplo si no se probó en un teléfono.
