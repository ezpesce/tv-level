# Nivelador TV - Toolkit

Editor visual + script de deploy automático.

## Estructura
```
toolkit/
├── profiles-editor.html   # Editor visual (abrir en Chrome/Edge)
├── deploy.ps1             # Script PowerShell: build + install + push + restart
├── tv-config.json         # Config IP TV + paths
└── README.md              # Este archivo
```

---

## Uso rápido

### 1. Configurar IP del TV (una sola vez)
Edita `tv-config.json`:
```json
{
  "tvIp": "192.168.68.114",
  "projectRoot": "C:\\dev\\tv-level",
  "apkRemotePath": "/sdcard/Download/NiveladorTV/NiveladorTV.apk",
  "adbPort": 5555
}
```

### 2. Editar perfiles
```bash
# Abrir en navegador
start C:\dev\tv-level\toolkit\profiles-editor.html
```
- Modifica valores (Trim, Limiter, Pre-EQ, Compresor por banda)
- Click **"Guardar en proyecto"** → selecciona `Profiles.java` en tu workspace
- El archivo se sobrescribe directo

### 3. Deploy completo (un comando)
```powershell
cd C:\dev\tv-level\toolkit
.\deploy.ps1
```
Hace: **build → install ADB → push a Download → restart service**

### 4. Acciones parciales
```powershell
.\deploy.ps1 -Action build      # Solo compila
.\deploy.ps1 -Action install    # Solo instala APK
.\deploy.ps1 -Action push       # Solo empuja a Download
.\deploy.ps1 -Action restart    # Reinicia servicio en TV
.\deploy.ps1 -Action logs       # Ver logs TVLevel
```

### 5. Cambiar IP temporal
```powershell
.\deploy.ps1 -TvIP 192.168.68.115
```

---

## Requisitos
- Windows + PowerShell 5+
- ADB en PATH (`adb devices` funciona)
- TV con **Depuración de red activada** (Ajustes > Opciones de desarrollador)
- Diálogo "Permitir depuración USB" aceptado en el TV

---

## Flujo habitual
1. `profiles-editor.html` → ajustes → **Guardar en proyecto**
2. `.\deploy.ps1` → espera ~30 seg
3. Probar en TV → repetir si hace falta

---

## Notas
- El editor usa **File System Access API** (Chrome/Edge). Si no funciona, usa "Descargar" y copia manual.
- `deploy.ps1` usa keystore de debug incluido en el repo.
- APK siempre va a `Download/NiveladorTV/NiveladorTV.apk` para instalación manual sin ADB.