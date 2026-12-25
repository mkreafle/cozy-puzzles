# Cozy Puzzles

Quiet, offline puzzle games for Android phones and e-ink readers. No ads, no accounts, no internet permission, no sounds and no animations.

![Home screen, hidden objects, a crossword and picture logic in color](docs/screenshots/color.png)

![The same games in the black and white e-ink look](docs/screenshots/e-ink.png)

- **Games:** word search, crosswords, Sudoku, word scramble, picture logic and hidden objects, each with three difficulties
- **Themes:** six to choose from, or one that follows the seasons and holidays by the date on the device. There is a black and white look for e-ink
- **Make it personal:** your own word lists, [puzzle packs](docs/puzzle-packs.md), and a [personal file](docs/personal-file.txt) with messages and special dates for someone you love

## Install

You need Android 11 or newer.

1. On the device, download the `.apk` file from the [latest release](../../releases/latest).
2. Open it. If Android asks, allow your browser or file app to install unknown apps.
3. Tap **Install**.

To update, install the newer file over the old one. Your progress is kept. The app can't check for updates itself, because it never goes online.

## Privacy

The app has no internet permission, so it can't send anything anywhere. Progress, settings, lists and
personal files stay on the device. You can save your progress to a file yourself in **Settings**, for moving to another device.

## Make it personal

1. Download the [personal file](docs/personal-file.txt) and fill in any parts you like: a welcome message, special dates, holidays, word lists.
2. Copy it to the device.
3. In the app, open **My Puzzles**, then **Add from a file**. You see what's in it before anything is added.

The file is ordinary text that anyone can read, so share it privately. If you fork this project, keep your filled-in copy
in `personal_files/`, which Git ignores.

## Build

You need JDK 21 and the Android SDK. These commands, and `install.sh`, expect them in `~/Android`; change the paths if yours are elsewhere.

    export JAVA_HOME=~/Android/jdk-21 ANDROID_HOME=~/Android/Sdk
    ./gradlew testDebugUnitTest assembleDebug

The test version is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install over USB

Once per phone: in **Settings → About phone**, tap **Build number** seven times. Then turn on
**USB debugging** under **System → Developer options**, plug the phone in, and tap **Allow**.

    ./install.sh          # the test version, "Cozy Puzzles Test"
    ./install.sh final    # the real, signed version

Both can be on the same device, and each keeps its own progress. Installing again updates without losing progress.

## The signed version

`./install.sh final` signs the app with a key kept outside this project, in `~/cozy-puzzles-key`
(or wherever `COZY_KEY_DIR` points). **Back that folder up.** Updates only install if they are signed with the same key.
Raise `versionCode` in `app/build.gradle.kts` for each new version.

To make your own key, create the folder with a keystore and a `key.properties` holding `storeFile`, `keyAlias` and `password`.

## Pictures

The Picture Logic drawings are in `tools/pictures/pictures.txt`. After changing them, run
`python3 tools/pictures/build.py`, which checks that each one can be solved without guessing.

## Hidden object scenes

Objects, rooms and the home screen's window are line art in `tools/scenes/`. After changing them, run `python3 tools/scenes/build.py`.
Add `--draw some/folder` to see them as pictures.

## Crosswords

Grids and clues are in `tools/crosswords/`. After changing them, run `python3 tools/crosswords/build.py`,
which checks everything and rewrites the app's copy. `fill.cpp` is the program that made the grids.

## Layout (`app/src/main/java/app/cozypuzzles`)

- `engine/` puzzle rules and generator, with no Android code
- `content/` word lists
- `data/` settings, saved progress, and the save-file format
- `ui/` screens, plus the color and e-ink looks

## License

Cozy Puzzles is under the [MIT License](LICENSE). The libraries built into the app are under the Apache License 2.0 and are listed in [licenses](licenses/README.md).
