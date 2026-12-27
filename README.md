# VoidBlocks

A block puzzle for Android. No ads, no analytics, no accounts, no internet.

- Drag three pieces onto an 8x8 grid. Full rows and columns clear.
- **Fair pieces.** Every set of three can always be placed in some order. The dealer never sees
  your score or play time.
- **Combos.** Each clearing move raises the combo and multiplies the points. Three placements in
  a row without a clear end it.
- **Unlimited undo**, even after game over or closing the app.
- **Every color is yours:** each block, the background, grid, text, buttons and effects. Five
  built-in themes, your own saved themes, and share codes.
- Sound, music, vibration, shake and animations each have their own switch.

## Build

Open the folder in Android Studio and press Run, or with JDK 17 or newer:

    ./gradlew :app:assembleRelease

The APK lands in `app/build/outputs/apk/release/`. It is signed with the local debug key, which is
fine for your own phone. Use a real key before publishing.

## Layout

- `engine/` is the game: board, scoring, dealer, undo log. Plain Kotlin with no Android code.
- `app/` is the Android app: Compose UI, themes, sound (synthesized, no audio files), storage.

Run all tests with `./gradlew test`. Screenshots are saved in `app/build/screenshots`.

Font: [Fredoka](licenses/Fredoka-OFL.txt), SIL Open Font License.
