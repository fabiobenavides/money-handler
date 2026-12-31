# Android release signing / Firma de Android

## English

The release application ID is `dev.fabesa.moneyhandler`. Debug uses a separate `.debug` package. Generate a dedicated owner-controlled PKCS12 key **once**, outside Git. Do not use the key from Notepad, Maleta Lista or Mandado Listo. Every fresh main-only workflow run uses versionCode `1000 + run_number` and versionName `1.0.<run_number>`. A rerun retains its original version. Never reset this numbering.

1. On Windows, confirm JDK 21 and authenticated GitHub CLI. Generate the key with a strong, unique password (PKCS12 uses the same keystore/private-key password). Keep at least two encrypted backups and preserve the password in your password manager.
```powershell
$dir = Join-Path $env:USERPROFILE "fabesa-signing"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$key = Join-Path $dir "money-handler-release.p12"
if (Test-Path $key) { throw "Existing release key: do not replace it" }
keytool -genkeypair -storetype PKCS12 -keystore $key -alias money-handler -keyalg RSA -keysize 4096 -validity 10000
```
2. In Settings → Environments create `android-release`; set deployment branches/tags to selected, allow exactly branch `main`, no tags. Protect main and review workflow changes. Never put credentials in repository-wide secrets.
3. Set the environment secrets and verify the public certificate fingerprint:
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | gh secret set MONEY_HANDLER_KEYSTORE_BASE64 --env android-release --repo fabiobenavides/money-handler
gh secret set MONEY_HANDLER_KEYSTORE_PASSWORD --env android-release --repo fabiobenavides/money-handler
keytool -list -v -storetype PKCS12 -keystore $key -alias money-handler
```
Enter the actual original password interactively; never paste it into chat. Store the SHA256 certificate fingerprint as environment variable `MONEY_HANDLER_CERT_SHA256` (not a secret); do not print or transmit the keystore itself.
4. After the workflow is merged into main and CI is green, start a fresh release:
```powershell
gh workflow run android-release.yml --ref main --repo fabiobenavides/money-handler
```
The unsigned build runs without credentials; an isolated signing job never checks out source or runs Gradle. It validates signature, fingerprint, version, app ID, release/non-debug status and alignment. Download only `money-handler-android-release-v1.0.N`, extract the signed APK; never install unsigned artifact. Check two successive releases install as an update without uninstalling. Actual signing/device test requires owner configuration.

## Español

El app ID de release es `dev.fabesa.moneyhandler`; debug tiene paquete separado `.debug`. Creá una clave PKCS12 propia **una sola vez**, fuera de Git. No reusés la de otras apps. Por cada ejecución nueva desde main se aumenta versionCode `1000 + run_number` y versionName `1.0.<run_number>`; reintentar el mismo run conserva versión. No reiniciés la numeración.

1. Con JDK 21 y GitHub CLI autenticado, ejecutá los comandos PowerShell del paso 1 en inglés. Conservá dos copias cifradas de la clave y la contraseña única y fuerte en un gestor.
2. En Settings → Environments creá `android-release`, restringido a la rama `main` sin tags. Protegé main y revisá cambios en workflows.
3. Ejecutá los comandos del paso 3. Introducí la contraseña original de forma interactiva y creá la variable de ambiente `MONEY_HANDLER_CERT_SHA256` con la huella del certificado. No compartás la clave ni su contraseña.
4. Tras integrar a main y pasar CI, ejecutá el comando del paso 4. Descargá únicamente el artefacto firmado `money-handler-android-release-v1.0.N`. No instales el intermedio sin firma. Probá dos versiones consecutivas sin desinstalar.

La firma está aislada de la compilación y verifica la identidad y versión de la APK. La configuración de la clave y la instalación física están pendientes.

[Android command-line signing](https://developer.android.com/build/building-cmdline) · [GitHub environments](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments)

