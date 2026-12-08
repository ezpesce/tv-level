# Versión de referencia — 2026-11-15 (v2.2)

## Marca de referencia
Esta es la versión estable de referencia desde el **14 de noviembre de 2026 - 21:17**.
**Ambos TVs funcionando perfectamente**: Comedor (192.168.68.114) + Dormitorio (192.168.68.113).

## Estado verificado en AMBOS TVs
- ✅ App `ar.ezpes.tvlevel` instalada y corriendo
- ✅ Servicio `LevelerService` en foreground (PID activo)
- ✅ Efecto `DynamicsProcessing` enganchado en sesión 0
- ✅ Perfil **Película** validado en contenido real (sin "ducking" en explosiones/trailers)
- ✅ Perfil **Música** con escalera de agudos (+2.0 @ 9kHz → +2.7 @ 13kHz)
- ✅ Perfil **Diálogo** con graves recortados a -2.5 dB (más nítido)
- ✅ Panel flotante funcional (abrir/cerrar, controles Perfil/Target/A/B, medidores actualizando)
- ✅ **AGC v2.1**: solo sube gain, nunca baja (evita "ducking" en explosiones/trailers)
- ✅ Auto-arranque configurado (Guardia de Seguridad)
- ✅ Sincronización automática a Google Drive (`G:\Mi unidad\Nivelador TV\`)

## Parámetros de referencia (v2.2)

### Pre-EQ unificado 6 bandas (añadida banda 13 kHz)

| Banda | Freq | **Diálogo** | **Película** | **Música** |
|-------|------|-------------|--------------|------------|
| 0 | 100 Hz | -0.5 | **+1.5** | +1.5 |
| 1 | 400 Hz | 0 | 0 | 0 |
| 2 | 1.2 kHz | +1.0 | +1.0 | +0.6 |
| 3 | 3.5 kHz | +1.6 | +1.6 | +0.8 |
| 4 | 9 kHz | **+2.0** | **+2.0** | +2.2 |
| 5 | 13 kHz | **+2.5** | **+2.5** | **+2.7** |

*Todos tienen escalera en agudos: 9kHz → 13kHz*

### Compresión MBC (bandas 2-3: 1kHz / 3.5kHz)

| Perfil | Banda | Thresh | Ratio | Attack | Release | Make-up |
|--------|-------|--------|-------|--------|---------|---------|
| **Diálogo** | 2 (1kHz) | -27 | 3.0 | **6ms** | 220ms | 1.6 |
| **Diálogo** | 3 (3.5kHz) | -26 | 2.5 | **6ms** | 200ms | 1.0 |
| **Película** | 2 (1kHz) | -27 | 3.0 | **6ms** | 220ms | 1.6 |
| **Película** | 3 (3.5kHz) | -26 | 2.5 | **6ms** | 200ms | 1.0 |
| **Música** | 2 (1kHz) | -21 | 1.6 | 35ms | 400ms | 0.8 |
| **Música** | 3 (3.5kHz) | -20 | 1.5 | 30ms | 380ms | 0.6 |

*Diálogo/Película: compresión media reforzada para atrapar picos vocales/explosiones. Música: hi-fi preservado.*

### Limiter

| Perfil | Threshold | Post-Gain | Attack | Release |
|--------|-----------|-----------|--------|---------|
| **Diálogo** | -6.5 dBFS | +4.5 dB | **0.5ms** | **100ms** |
| **Película** | -6.5 dBFS | +4.5 dB | **0.5ms** | **100ms** |
| **Música** | -6.0 dBFS | +4.0 dB | 1ms | 80ms |

### AGC v2.1 (solo sube, nunca baja)

| Parámetro | Valor |
|-----------|-------|
| Target por defecto | −18 dBFS (ajustable −26 a −10 dB) |
| Ventana de referencia | ~25 s (factor 0.02/ciclo) |
| Deadband | ±2.5 dB |
| Step máx/ciclo (500 ms) | **+0.35 dB** (solo positivo) |
| Clamp extra gain | 0 … +2 dB |
| Decay en silencio | −0.1 dB / 500 ms |
| Decay por encima de target | −0.05 dB / 500 ms |
| Solo actúa con audio | RMS > −60 dBFS, olvida referencia tras 1.5 s de silencio |

### IPs de los TVs
| TV | IP | Estado |
|----|-----|--------|
| Comedor | 192.168.68.114:5555 | ✅ Funcionando |
| Dormitorio | 192.168.68.113:5555 | ✅ Funcionando |

### Rollback
Para volver a esta versión exacta:
```bash
git checkout <commit-hash-de-esta-version>
# o restaurar desde backup si no hay git
```

### Comandos útiles
```powershell
cd C:\dev\tv-level\toolkit
.\deploy.ps1              # Deploy completo (build + install + push + restart + copy to GDrive)
.\deploy.ps1 -Action build # Solo compila y copia a GDrive
.\deploy.ps1 -Action logs  # Ver logs TVLevel
```

### APK actual
- TV Comedor: `Download/NiveladorTV/NiveladorTV.apk`
- TV Dormitorio: `Download/NiveladorTV/NiveladorTV.apk`
- PC/Google Drive: `G:\Mi unidad\Nivelador TV\NiveladorTV.apk`