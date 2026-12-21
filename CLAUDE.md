# QuenchKwest

Android water tracker with cat buddies. Kotlin and Jetpack Compose, single `app` module, package `hero.water`, sources flat in `app/src/main/java/hero/water/`. minSdk 33.

## Commands

- Tests: `./gradlew testDebugUnitTest`
- Debug build: `./gradlew assembleDebug`
- Health Connect is off by default; enable with `-PhealthConnectEnabled=true`.

Builds need `app/google-services.json`, which is gitignored.

## Code

- Profile and day logs are stored in SharedPreferences (`Store` in `Model.kt`) and mirrored to Firestore by `Sync.kt` when signed in. A new persisted field has to be handled in both.
- Code comments were deliberately removed from this codebase; don't add them back.

## Branches and releases

- Branch from `develop` and open PRs against it.
- A push to `release` publishes a GitHub release marked latest, which the in-app updater (`Update.kt`) offers to installed users. Push there only when asked.

## Secrets

Don't read or commit `local.properties`, `*.jks` or `app/google-services.json`.

## Plugin precedence

If the `ponytail` plugin is re-enabled: `superpowers` decides the process (design approval, tests first) and `ponytail` only decides how small the code is.
