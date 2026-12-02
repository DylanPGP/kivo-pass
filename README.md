# Kivo Pass (beta)

Gestor de contraseñas y autenticador TOTP para Android. Todo se guarda cifrado en el propio teléfono; la app no envía datos a ningún servidor.

## Funciones
- **Contraseñas**: guardar, buscar, editar, eliminar y marcar favoritas. Generador seguro (`SecureRandom`) y medidor de fortaleza.
  - Deslizar **→** copia usuario/correo · deslizar **←** copia contraseña · tocar abre el detalle · mantener pulsado abre el menú.
  - Iconos de sitios (Ajustes, desactivado por defecto): descarga el favicon directamente del sitio de la URL guardada.
- **Autenticador TOTP** (RFC 6238, SHA1/256/512, 6 u 8 dígitos): código con contador, copiar con un toque, favoritas, subir/bajar.
  - Escanear QR con cámara (CameraX + ZXing, local) · importar QR desde la galería (selector de fotos del sistema, sin permisos) · entrada manual.
  - Acepta `otpauth://totp/...` y la exportación por lotes de Google Authenticator (`otpauth-migration://`).
- **Tarjetas**: diseño de tarjeta con número y vencimiento censurados hasta pulsar «Ver datos».
- **Frase semilla**: palabras ocultas hasta que las revelas.
- **Auditoría**: contraseñas repetidas, débiles, antiguas y sin 2FA (análisis local).
- **Ajustes**: idioma (es/en), método de acceso, bloqueo automático, bloquear capturas, borrado del portapapeles, copia de seguridad cifrada.

## Seguridad
- Bóveda: AES-256-GCM (JCA), nonce nuevo en cada escritura. Nada en texto plano en disco.
- Clave de la bóveda: 32 bytes aleatorios protegidos según el método de acceso:
  - Acceso rápido → Android Keystore.
  - Patrón / Contraseña → Argon2id (64 MiB, t=3, p=2) + AES-GCM, y vuelto a cifrar con Keystore.
  - Biometría → clave de Keystore con `BiometricPrompt` (CryptoObject, BIOMETRIC_STRONG).
- Bloqueo progresivo tras 5 intentos fallidos, bloqueo automático, `FLAG_SECURE`, portapapeles marcado como sensible y borrado automático.
- `allowBackup=false`, sin tráfico HTTP en claro. Único permiso de red: favicons (opcional).
- Aviso: con Biometría, cambiar o borrar las huellas invalida la clave. Haz una copia de seguridad cifrada.

## Compilar
Requiere JDK 17 y Android SDK 34.
```
gradle testDebugUnitTest assembleRelease
```
Genera dos APK en `app/build/outputs/apk/release/`: `arm64-v8a` (64 bits) y `armeabi-v7a` (32 bits).
El workflow `.github/workflows/build.yml` lo hace en GitHub Actions y sube ambos como artefactos.
La versión release va firmada con la clave de depuración (beta). Para publicar, configura tu propio keystore.
