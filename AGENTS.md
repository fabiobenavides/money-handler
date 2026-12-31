# Money Handler development guidance
- Native Kotlin + Jetpack Compose + Material 3, no WebView or hybrid runtime.
- Use feature branches targeting develop. Promote changes to main only through a reviewed PR after CI/security checks pass.
- Preserve dev.fabesa.moneyhandler permanent release ID; debug has .debug suffix.
- Keep UI, domain logic and storage separated as features grow. Prefer simple ViewModels and repositories over unnecessary abstractions. Local Room and DataStore are planned, not yet required.
- Money must use exact decimal or integer minor-unit arithmetic with explicit currency; never Float/Double for financial amounts. Do not log personal financial data or add network permissions, telemetry or AI without an explicit product decision.
- Validate input, backup/restore and migrations; test offline and Android updates. Never add sample real customer data.
- Run ./gradlew lintDebug testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease before PR; run connectedDebugAndroidTest on device/emulator.
- Do not commit keystores, passwords, signing properties or APKs. Never expose signing credentials to PR jobs; releases only via the main-only protected environment.
- Pin dependency and action versions, update via Dependabot and test; do not bypass failing checks.
