# CLAUDE.md

DDT Navi Voice: the offline speech engine app for DDT Navi (`DDTNavi/navi`). Android, Kotlin,
package `hu.ddt.navi.voice`, arm64-v8a only, GPL-3.0-or-later, Sherpa-ONNX pinned in
`gradle/libs.versions.toml`. See `README.md`.

Owner's rules (they apply here as in DDTNavi/navi):

- Commits and pull requests are authored by the owner only: no `Co-Authored-By` line and no mention
  of Claude or any AI in commit messages or PR descriptions.
- No em dashes or en dashes anywhere: code, comments, UI text, commits, docs.
- `main` is protected: land work through a pull request from a branch.
- Never commit secrets or keys: `keystore.properties`, `*.jks`, `*.keystore`, `local.properties`.
- Free data only: models must be under a licence on `ModelManifest.ALLOWED_LICENCES`; never a
  non-commercial one (Meta MMS is out).
- CI runs only by hand (`workflow_dispatch`), never on push or pull request, and nothing publishes
  an APK. Merge a PR when `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes locally and
  say so in the PR. Every build here is a debug build with a throwaway key.
- Keep action versions pinned to exact releases.
