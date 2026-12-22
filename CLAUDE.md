# QuenchKwest

Android water tracker with cat buddies. Kotlin and Jetpack Compose, package `hero.water`, sources flat in each module's `src/main/java/hero/water/`. minSdk 33.

- `app`: the phone app.
- `wear`: the Pixel Watch app. It gets its data from the phone and has no account or storage of its own.
- `shared`: drinks, units, moods, cat frames, font and the phone and watch message format (`WatchData.kt`).

## Commands

- Tests: `./gradlew testDebugUnitTest`
- Debug build: `./gradlew assembleDebug` (phone and watch)
- Health Connect is off by default; enable with `-PhealthConnectEnabled=true`.

Builds need `app/google-services.json`, which is gitignored.

## Code

- Profile and day logs are stored in SharedPreferences (`Store` in `Model.kt`) and mirrored to Firestore by `Sync.kt` when signed in. A new persisted field has to be handled in both.
- Code comments were deliberately removed from this codebase; don't add them back.

## Branches and releases

- Branch from `develop` and open PRs against it.
- A push to `release` publishes a GitHub release marked latest, which the in-app updater (`Update.kt`) offers to installed users. Push there only when asked.
- The updater takes the first `.apk` in a release, so the watch app is attached as a `.zip`. Phone and watch must keep the same application id and signing key or they cannot talk to each other.

## Secrets

Don't read or commit `local.properties`, `*.jks` or `app/google-services.json`.

## Plugin precedence

If the `ponytail` plugin is re-enabled: `superpowers` decides the process (design approval, tests first) and `ponytail` only decides how small the code is.
