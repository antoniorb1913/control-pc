# Entorno de desarrollo

Estado del PC comprobado el **15 de diciembre de 2026**. Las versiones exactas se fijarán al instalar las herramientas en la tarea T02.

| Herramienta | Estado actual | Previsión |
|---|---|---|
| Windows 11 Pro | Instalado | Correcto |
| Git | 2.55.0.windows.5 | Correcto |
| .NET SDK | No hay ningún SDK instalado; sí hay runtimes 8.0.29 y 9.0.19 | Instalar .NET 10 LTS SDK en T02 |
| Java | Hay un JRE 8 (`java 1.8.0_501`) en el PATH, sin `javac` | No sirve para Android; usar el JDK que incluye Android Studio o un JDK compatible en T02 |
| Android SDK / adb | No instalados; `ANDROID_HOME` y `ANDROID_SDK_ROOT` vacíos | Instalar Android Studio y el SDK en T02 |
| Móvil Android de pruebas | Por confirmar versión y depuración USB | Se usará el móvil real |
| PawnIO | No instalado | Solo se instalará en T03/T04, con consentimiento explícito |
| Inno Setup o WiX | Pendiente de decisión | Se decide en ADR dentro de T18 |

## Instalación prevista (T02)

1. **.NET 10 LTS SDK** desde la página oficial de [descargas de .NET](https://dotnet.microsoft.com/download).
2. **Android Studio** desde la página oficial de [Android Studio](https://developer.android.com/studio), incluyendo Android SDK, platform-tools y el JDK que distribuye.
3. Configurar `ANDROID_HOME` (o `local.properties` del proyecto Android) y `JAVA_HOME` si hace falta usar el JDK fuera de Android Studio.
4. Verificar las herramientas en una terminal nueva de PowerShell:

```powershell
dotnet --list-sdks
java -version
adb version
git --version
```

Resultado esperado: aparece un SDK 10.x de .NET, la versión de Java compatible con el proyecto Android, la versión de adb y Git 2.55 o superior.

## Notas

- No se instalará software nuevo durante T01. T01 solo documenta el entorno y prepara la estructura.
- No se instalará PawnIO ni ningún driver de kernel hasta disponer de una tarea de sensores aprobada. La instalación pedirá permisos de administrador de forma explícita.
- Para el MVP no es obligatorio usar un emulador de Android; las pruebas se harán en el móvil físico.
- Los comandos de calidad del proyecto (dotnet format, ktlint, detekt, Android Lint) se configuran en T02.
