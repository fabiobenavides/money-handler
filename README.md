# Money Handler

[English](#english) · [Español](#español)

## English

Native Android personal-finance app. Create and list local bank accounts with a name, Banco Popular (default and only bank for now), CRC (default) or USD, and an opening balance. Open any account to record manual credits/debits with a positive amount, editable movement date (default today) and optional reason. Current balance is shown on each account card and above reverse-chronological movements grouped by day with a single net total at the end of each day. Delete an erroneous movement after confirmation; the account balance and daily total recalculate immediately. Set an optional, editable spending target separately for each account in the current calendar month. Account cards and detail show debits posted this month against the target, percent used, remaining amount or excess. Green: below 30%; orange: 30%–less than 80%; red: 80% or above. Credits, opening balances, earlier months and other accounts do not count. Targets automatically renew each calendar month at the same amount; only monthly spending resets. Editing changes the amount for the current and future months. Removing a target stops renewal without removing movements. No actual bank connections, transfers, network permission, AI, or telemetry. Values are stored as exact integer minor units in versioned app-private SQLite. Enter a dot or comma for decimals, without thousands separators. Use trial data only until app-level encryption and backup are ready. Kotlin, Jetpack Compose and Material 3, with a single application module. Spanish (Costa Rica) is the default regardless of device language. Switch to English or back using the compact ES/EN selector in the top bar; the choice is saved locally. Light/dark follows the system.

### Run locally
Install Android Studio, Android SDK 36 and JDK 21 (compile target Java 17). Open the repository root, sync Gradle, select a phone/emulator (Android 8.0/API 26 or newer), and run debug. On Windows:
```powershell
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```
Linux/macOS: replace `.\gradlew.bat` with `./gradlew`. Debug installs as `dev.fabesa.moneyhandler.debug`, not as the signed release. Unsigned release APKs are not for installation.

### Development and release
Feature branches target develop, then a reviewed PR promotes develop to main. CI validates the Gradle wrapper, lint, unit tests, Android test compilation, debug and unsigned release; the emulator workflow executes the startup smoke test on demand. Security uses CodeQL Java/Kotlin manual build, Gitleaks, dependency graph and dependency review. Dependabot proposes Gradle and Actions updates. See [DevSecOps setup](docs/devsecops.md) and [release signing](docs/android-release-signing.md).

### Roadmap
First feature: create/list bank accounts with exact currency amounts and native local persistence. Second feature: account movement history and exact derived balance, preserving accounts through SQLite v1→v2 migration. Monthly per-account budgets use additive SQLite v1/v2→v3 migration; previous accounts and movements are preserved. Next: settings and secure backup/restore.

## Español

Aplicación nativa Android para finanzas personales. Creá y consultá cuentas locales con nombre, Banco Popular (predeterminado y único por ahora), CRC (predeterminada) o USD y saldo de apertura. Entrá a una cuenta para registrar créditos y débitos manuales con monto positivo, fecha editable (hoy por defecto) y motivo opcional. El saldo actual se muestra en cada tarjeta de cuenta y arriba del historial descendente, agrupado por día con un único total neto al final de cada día. Eliminá un movimiento erróneo tras confirmar; el saldo y total diario se recalculan de inmediato. Definí una meta de gasto opcional y editable por cuenta para el mes calendario actual. Cada tarjeta y el detalle muestran débitos del mes, porcentaje utilizado, disponible o exceso. Verde: menos de 30%; anaranjado: 30% a menos de 80%; rojo: 80% o más. No se suman créditos, saldo de apertura, otros meses ni otras cuentas. La meta se renueva automáticamente cada mes calendario con el mismo monto; solo se reinicia el gasto del mes. Al editarla cambiás el monto para el mes actual y los siguientes. Al quitarla se detiene la renovación sin eliminar movimientos. Sin conexiones bancarias reales, transferencias, permiso de red, IA ni telemetría. Los montos se guardan como unidades menores enteras exactas en SQLite privada de la app, con esquema versionado. Usá punto o coma para los decimales, sin separadores de miles. Usá datos de prueba hasta contar con cifrado de aplicación y respaldo. Kotlin, Jetpack Compose y Material 3, en un solo módulo. Español (Costa Rica) por defecto sin importar el idioma del dispositivo. Cambiá a inglés o español desde el selector compacto ES/EN en la barra superior; la elección se guarda localmente. Tema claro/oscuro según el dispositivo.

### Ejecutar localmente
Instalá Android Studio, Android SDK 36 y JDK 21 (compilación Java 17). Abrí la raíz del repositorio, sincronizá Gradle y ejecutá debug en un dispositivo/emulador (Android 8.0/API 26 o superior). En Windows:
```powershell
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```
En Linux/macOS usá `./gradlew`. Debug se instala como `dev.fabesa.moneyhandler.debug`, distinto del release firmado. APK sin firma no es instalable.

### Desarrollo y releases
Ramas por feature hacia develop; promoción a main mediante PR revisado. CI valida Gradle Wrapper, lint, tests unitarios, compilación de tests Android y APK debug/release sin firma. El workflow manual de emulador ejecuta la prueba de arranque. Seguridad: CodeQL Java/Kotlin con compilación manual, Gitleaks, grafo y revisión de dependencias. Dependabot actualiza Gradle y Actions. Ver [DevSecOps](docs/devsecops.md#español) y [firma](docs/android-release-signing.md#español).

### Roadmap
Primer feature: crear y consultar cuentas con montos exactos y persistencia local nativa. Segundo feature: historial de movimientos y saldo calculado exacto, conservando cuentas en migración de SQLite v1→v2. Metas por cuenta con migración aditiva SQLite v1/v2→v3, que conserva las cuentas y los movimientos anteriores. Siguientes: preferencias y respaldo/restauración segura.
