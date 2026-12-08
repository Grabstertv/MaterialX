# Contributing to MaterialX

Thanks for helping. A few things keep the project easy to work on.

## Before you start
- For anything bigger than a small fix, open an issue first, so we can agree on the approach.
- MaterialX talks to X's private web endpoints. Never commit cookies, tokens, HAR files or screenshots that show someone's private data.

## Code
- Kotlin, Jetpack Compose, Material 3 Expressive. Prefer M3E components (button groups, floating toolbars, shape morphs) and `MaterialTheme.motionScheme` springs over hand-rolled animation.
- Touch targets are at least 48 dp.
- Everything must work on both a phone-sized screen and a wide (unfolded / tablet) screen.
- Keep network parsing in `core/network` (pure Kotlin) and add a unit test when you parse something new.

## Checks
```sh
./gradlew assembleDebug test
```
Please run these before opening a pull request. There is no CI on pull requests.

## Pull requests
- One topic per pull request, small commits with short plain messages.
- Add a bullet to `CHANGELOG.md` for anything a user would notice.

## License
By contributing you agree that your contribution is licensed under the [GPL-3.0](LICENSE).
