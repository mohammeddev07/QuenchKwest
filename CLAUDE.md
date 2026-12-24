# QuenchKwest

- The phone (`app`) owns all data. The watch (`wear`) only shows it and sends drinks back; don't give it an account or storage.
- A new synced profile or day field must be handled in both `Store` (`Model.kt`) and `Sync.kt`, or it is lost across devices.
- Don't add code comments; they were deliberately removed.
- Branch from `develop` and open PRs against it.
- Git hooks run the unit tests and both release builds before every commit and push. If they block you, fix the cause; never use `--no-verify`. Allow up to 10 minutes for the command.
- In a new clone, turn the hooks on first: `git config core.hooksPath .githooks`.
- Never push or merge to `release` unless asked: it publishes a release that the in-app updater offers to every user.
- The updater takes the first `.apk` in a release, so attach the watch app only as a `.zip`.
- Phone and watch must keep the same application id and signing key, or they can't talk to each other.
- Never read or commit `local.properties`, `*.jks` or `app/google-services.json`.
- If the `ponytail` plugin is re-enabled, `superpowers` decides the process and `ponytail` only decides how small the code is.
