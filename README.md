# LumaCam

Cámara Android 10+ en español. Tocá el visor para enfocar y el círculo para disparar. Cada toma pasa por un filtro local y se guarda automáticamente en DCIM/LumaCam. Esperá el aviso de guardado antes de cerrar la app. Si no se puede procesar, intenta guardar el JPEG original.

Natural ajusta sombras según la luz y suaviza pequeñas variaciones de color. Noche aumenta esa corrección y reduce el enfoque artificial. Ambos trabajan sobre una toma, sin modelos generativos, conexión ni servicios externos. El resultado depende de la escena. La copia procesada se codifica en JPEG 97 sin conservar EXIF. La resolución la elige CameraX. El zoom es digital y el flash depende del hardware.

## Compilación

GitHub Actions ejecuta las pruebas nativas, compila y verifica la firma de depuración. En Actions elegí LumaCam APK, abrí la ejecución exitosa y descargá el artefacto LumaCam. Extraé LumaCam.apk. La clave de depuración puede variar entre ejecuciones.

Para desarrollo usá JDK 17, Gradle 8.9, SDK 35, NDK 27.0.12077973 y CMake 3.22.1. Ejecutá `gradle :app:assembleDebug`.

## Prueba en dispositivo

Probá una escena a contraluz y otra con poca luz. Revisá orientación y textura de las fotos en Galería, ambas cámaras, enfoque táctil y permiso denegado. La interfaz es vertical. La captura sigue el sensor de orientación. «Ver foto» abre la última toma de la sesión.
