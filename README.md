# Nivelador TV (`ar.ezpes.tvlevel`)

Procesador de audio para Android TV que actúa sobre **la mezcla global de Android** (sesión 0): todo
lo que suena por las apps del televisor pasa por acá. Sin root, sin modificar el firmware.

Vive en **`C:\dev\tv-level`** (disco local, fuera de OneDrive).

## Por qué existe

Reemplaza la app *TV Audio Leveler* (`com.codex.tvleveler`) de la carpeta de Codex, conservando la
técnica que funcionaba —`DynamicsProcessing` sobre la sesión 0, construido con
`DynamicsProcessing.Config.Builder`— y cambiando lo dos cosas que no convencían: **el procesamiento
(el audio sonaba apagado)** y **la interfaz**.

### El arreglo del "apagado"

La app anterior comprimía todo lo que hay arriba de 2,4 kHz como **una sola banda con ataque rápido**
y limitaba en −3 dBFS: eso come los transientes que dan aire y cuesta 2 dB de volumen. Acá:

- **5 bandas** en 100 / 300 / 1000 / 3500 Hz, con la banda aguda como la más suave de todas
  (ratio 1,5 · ataque 35 ms · umbral −22 dB).
- **Pre-EQ** que levanta 3,5 kHz (+1,0 dB) y 9 kHz (+1,8 dB) en el perfil Nivelado.
- **Limitador en −1 dBFS** (ratio 12, ataque 1 ms) en vez de −3, así vuelven 2 dB de volumen sin
  perder el techo.
- **Medios**: las bandas de 300–1000 y 1k–3,5k comprimían con ratio 1,9/1,7 y casi sin make-up, así
  que perdían nivel y el EQ les devolvía 0,4 dB: eso apagaba la voz y el cuerpo del audio. Ahora
  comprimen menos (−24 y −22 dB de umbral), llevan +1,8 y +1,6 dB de make-up, y el pre-EQ sube
  0,6 dB en 400 Hz y 1,2 dB en 1,2 kHz.

### Nivelación de largo plazo (AGC)

La app anterior tenía umbrales fijos, así que un canal flojo y un aviso fuerte seguían distintos.
Acá hay un lazo cerrado lento: un `Visualizer` sobre la sesión 0 mide el nivel de salida y el
controlador corrige la ganancia de entrada hacia un objetivo.

- Paso máximo 0,4 dB cada 500 ms (≈0,8 dB/s), con zona muerta de 1,5 dB: no pelea con los compresores.
- Corrección acotada a ±8 dB.
- Sólo actúa si hubo audio en el último segundo y medio, así no sube el ruido de fondo en silencio.
- Como el ajuste está **antes** de los compresores y del limitador, el techo sigue siendo techo.

## Perfiles

| Perfil | Para qué | Carácter |
|---|---|---|
| **Nivelado** | Uso general | 5 bandas, ratio 1,5–2,2, aire +1,8 dB |
| **Diálogo** | Series y películas | presencia +1,6 dB en 3,5 kHz, medios más firmes |
| **Música** | Música y radio | ataques lentos (30–50 ms), ratios bajos, deja los transientes |

## Interfaz

Una sola pantalla: estado, barra de nivel de salida, tres tarjetas de perfil, nivel objetivo (±1 dB
entre −26 y −10), **Asignar botón**, **Probar panel**, **Control en pantalla**, Bypass A/B y Detener.
La app arranca el procesamiento al abrirse y vuelve sola después de un reinicio si estaba activa.

### Panel flotante

Se abre con el botón del control que elijas (Asignar botón → apretarlo) o desde la app. Se queda en
pantalla hasta que lo cierres con **Ocultar**, con **Atrás** o con el mismo botón. Una columna, un
control por fila, con el ítem enfocado pintado en verde:

**El botón aprendido se reconoce por código Y scan code.** Los controles de TCL mandan varios botones
de acceso rápido compartiendo el código (o el scan) del botón aprendido; cuando el filtro comparaba
"código O scan" se tragaba YouTube, Netflix y Ajustes. Ahora exige que coincidan los dos, y todo lo
demás pasa intacto.

| Fila | Qué hace |
|---|---|
| Bypass · A/B | procesado sí/no, en el momento |
| Cambiar perfil | rota Nivelado → Diálogo → Música |
| Graves · Medios · Agudos | intensidad de **nivelación** de esa zona: ±0,5 por pulsación, entre −6 y +6 |

### Los controles de zona actúan sobre la compresión, no sobre el tono

Cada unidad de `comp` en una zona cambia **el compresor de esas bandas**, no un ecualizador:

| Parámetro de la zona | Por unidad | Efecto |
|---|---|---|
| Umbral | −1,5 dB | empieza a comprimir antes: la zona se nivela más |
| Ratio | +0,25 | comprime más fuerte por encima del umbral |
| Make-up | +0,4 dB | compensa el nivel para que no suene más bajo |

Con `comp +2` en Medios, esa zona reacciona más a su propio nivel que graves y agudos: es un cambio
de dinámica por frecuencia, que es lo que hace un procesador multibanda. El EQ del perfil (aire,
presencia, cuerpo) queda fijo y es independiente de estos controles.

Se guardan y sobreviven al cambio de perfil y al reinicio.

## Compilar

```powershell
cd C:\dev\tv-level
$env:JAVA_HOME    = "C:\dev\toolchain\jdk17\jdk-17.0.20.1+1"
$env:ANDROID_HOME = "C:\dev\toolchain\android-sdk"
.\gradlew.bat assembleRelease
```

El APK queda en `app\build\outputs\apk\release\app-release.apk`.

Instalar y dar el permiso que necesita el AGC:

```powershell
adb -s 192.168.68.113:5555 install -r app\build\outputs\apk\release\app-release.apk
adb -s 192.168.68.113:5555 shell pm grant ar.ezpes.tvlevel android.permission.RECORD_AUDIO
```

### Distribución: la APK vive en el televisor

Cada compilación se copia además a la carpeta del televisor, para poder instalarla desde un
explorador de archivos sin usar ADB:

```
/sdcard/Download/NiveladorTV/NiveladorTV.apk    ← última versión
/sdcard/Download/NiveladorTV/LEEME.txt          ← instrucciones
```

Se actualiza después de cada build:

```powershell
adb -s 192.168.68.113:5555 push app\build\outputs\apk\release\app-release.apk /sdcard/Download/NiveladorTV/NiveladorTV.apk
```

Comprobar que el efecto quedó enganchado en la mezcla:

```powershell
adb -s 192.168.68.113:5555 shell "dumpsys media.audio_flinger | grep -E 'effects for session 0|name: Dynamics'"
```

Debe mostrar `Dynamics Processing` entre los efectos de la sesión 0 (el otro efecto es el
`Visualizer` del AGC, no un segundo procesador).

### Arranque automático en TCL: hay que habilitarlo a mano

El firmware de TCL bloquea los receptores de arranque y el enlace de servicios en el boot si la app
no tiene el permiso de lanzamiento automático. En el log se ve así:

```
TclAppBoot: calleePkgName='ar.ezpes.tvlevel', bootType='broadcast',
            broadcastAction='BOOT_COMPLETED', isAllow='false',
            reason="callee_does't_have_OP_AUTO_START_permission."
ActivityManager: forbid bind service ...RecallAccessibilityService
```

`appops set ar.ezpes.tvlevel APP_AUTO_START allow` **no alcanza**: TCL lo vuelve a poner en `ignore`
en cada arranque, porque consulta su propia lista. El permiso se da en la TV:

**Guardia de Seguridad → Escudo de Autorización → Permiso de Lanzamiento Automático**

Ahí, poner *Administrador automático* en **Cerrado** deja ver un selector por app: buscar
**Nivelador TV** y dejarlo en **Abierto**. Después se puede volver el modo global a *Abierto*: el
permiso por app queda guardado.

Verificado después de un reinicio: el servicio vuelve solo, el atajo de accesibilidad se enlaza y el
efecto queda enganchado **sin abrir la app**.

## Límites conocidos

- **La entrada HDMI directa no pasa por acá**: el firmware la lleva por fuera de la ruta de audio de
  Android. Las apps del televisor sí.
- **Dos procesadores a la vez se suman**: no conviene tener esta app y la anterior activas juntas.
- El AGC necesita `RECORD_AUDIO`; sin ese permiso el procesamiento funciona igual pero sin
  nivelación automática ni medidor.
- El limitador de la plataforma no tiene look-ahead; el techo se respeta pero no hay anticipación.

## Crédito

La técnica de enganchar `DynamicsProcessing` en la sesión 0 y el uso de
`DynamicsProcessing.Config.Builder` vienen de la app *TV Audio Leveler* (`com.codex.tvleveler`) que
está en `C:\Users\ezpes\Documents\Codex\2026-10-21\...\outputs\tv-audio-leveler`. Este proyecto
reutiliza ese camino y cambia el ajuste de audio y la interfaz.
