# DevSecOps

## English
- Branches: main (release only), develop (integration), feat/* from develop. Review PRs; do not merge failing checks.
- After CI has run, the repository owner creates branch rulesets for both main and develop: require PR, require successful checks **Lint, tests and APK**, **CodeQL Kotlin**, **Secret scan**, **Dependency review**; block force pushes and deletions. If working solo, review diffs but do not require an impossible second reviewer. Protect workflow changes. Enable dependency graph, Dependabot alerts/security updates, and GitHub secret scanning/push protection if available. CodeQL advanced workflow must not conflict with default code scanning setup. Initial dependency graph submission runs on pushes after merging; review the resolved graph and alerts. Dependency review is not a guarantee that all runtime dependencies are safe.
- CI builds the debug APK (separate application ID) and unsigned release and compiles Android tests. Use Android smoke workflow manually to execute Compose UI test, then validate startup and update on an actual phone. Reports and CI check statuses are the evidence; do not assume a compiled APK was physically tested.
- GitHub Actions pinned by commit, Gradle distribution SHA256 pinned to published checksum, Wrapper validated by setup-gradle, dependencies pinned in version catalog and updated by Dependabot. The initial project does not claim complete transitive dependency locking/verification; add reviewed verification metadata/lockfiles after first successful resolution. No signing credentials in CI/security jobs.
- CodeQL uses Java/Kotlin **manual build**, not no-build; Gitleaks handles secrets; dependency review rejects high/critical findings newly introduced where dependency graph data is available. Gradle dependency submission runs only on main/develop.
- Release flow is manual, main-only and isolated as described in [android-release-signing.md](android-release-signing.md).

## Español
- Ramas: main (releases), develop (integración), feat/* desde develop; no mergear con checks fallidos.
- Cuando CI ya se haya ejecutado, configurá rulesets para main y develop: requerir PR y checks exitosos **Lint, tests and APK**, **CodeQL Kotlin**, **Secret scan**, **Dependency review**; prohibir borrado y force-push. Si trabajás solo no exijás un segundo revisor imposible. Activá grafo de dependencias, alertas/actualizaciones Dependabot, secret scanning/push protection si están disponibles. CodeQL usa configuración avanzada; no duplicar con configuración predeterminada. La primera entrega del grafo ocurre al integrar; revisar dependencias resueltas y alertas. Revisar dependencias no garantiza ausencia total de vulnerabilidades.
- CI compila las variantes y tests Android; el workflow de emulador ejecuta el smoke de Compose manualmente. Validá también en dispositivo físico. Compilar no equivale a probar instalación.
- Actions fijadas por SHA, Wrapper validado y distribución Gradle con checksum oficial; dependencias fijadas en catálogo y actualizadas mediante Dependabot. Pendiente generar y revisar bloqueo/verificación completa de dependencias transitivas tras resolverlas. Nunca usar claves en jobs CI/seguridad.
- CodeQL analiza Java/Kotlin con compilación manual; Gitleaks detecta secretos y la revisión de dependencias bloquea vulnerabilidades altas/críticas nuevas cuando los datos del grafo están disponibles. Envío del grafo solo en main/develop.
- Release manual desde main: [firma](android-release-signing.md#español).

References: [CodeQL build modes](https://docs.github.com/en/code-security/reference/code-scanning/codeql/build-options-for-compiled-languages), [Dependency review](https://docs.github.com/en/code-security/concepts/supply-chain-security/dependency-review), [Gradle wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html).

