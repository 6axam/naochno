# Naochno

Naochno is an offline Android app for teaching science in Ukrainian. Its landscape interface is designed for phones, tablets and interactive whiteboards.

The prototype lets you browse physics, chemistry and biology topics for grades 7–11. The first chemistry topic for grade 7, **«Хімія. Перші кроки»**, opens as a tap-through lesson with illustrations and a simple animation.

## Current status

This is an early prototype. The topic lists are available, but only the first grade 7 chemistry lesson is implemented. The chemistry sandbox includes a searchable library, draggable particles and a small curated set of reaction and atomic assembly models. Each reaction displays its assumed conditions. The list is incomplete and does not predict arbitrary chemical reactions. The other subject sandboxes and remaining lessons are not implemented yet. The first lesson introduces the topic; it does not yet cover all recommended practical activities in depth.

Lessons work offline. An internet connection is needed to check for and download updates from GitHub. The app uses native Android Views, is built with Java, and requires Android 6.0 (API 23) or later.

## Download

Download the APK from [GitHub Releases](../../releases). The current APK is a debug build intended for testing. Android may ask you to allow installation from your file manager or browser.

## Updates

The app checks the latest GitHub release when opened. You can also tap **Оновлення** on the home screen. If a newer version is available, the app downloads its APK, verifies its SHA-256 digest against GitHub release metadata, and opens the Android installer. Android asks for confirmation and may require permission to install updates from Naochno.

An app version without this feature must first be updated manually. Published updates must keep the same Android signing key as the installed app. A separately built debug APK generally uses a different key and cannot update this release without uninstalling it first.

For future releases, use a version tag such as `v0.5.1` and attach an APK named `naochno-0.5.1.apk`. The app reads the latest non-prerelease GitHub release and requires the asset's SHA-256 digest.

## Build

Install JDK 17 and Android SDK Platform 35 with Build Tools 35.0.0, then run:

```sh
./gradlew assembleDebug testDebugUnitTest
```

The APK will be at `app/build/outputs/apk/debug/app-debug.apk`. You can also open the project in Android Studio. The interface is in Ukrainian.

## Chemistry sandbox catalog

The app ships the [reaction catalog](app/src/main/resources/ua/naochno/app/reactions.json) as an offline resource. Each entry has two reactant terms, one or more products, positive integer coefficients and a Ukrainian condition label. For reactions, add references to the catalog’s `sources` map. The `atomic_model` kind is used for schematic assembly from atoms. Keep reactant formulas free of phase symbols and use `↑` or `↓` on products to mark evolved gas or a precipitate. Run `./gradlew testDebugUnitTest` to check atom balance and detect duplicate reactant pairs.

## Curriculum sources

Topic lists for grades 7–9 follow these model curricula recommended by Ukraine's Ministry of Education and Science (MON):

- [Physics, grades 7–9 — Kreminskyi et al. (2023)](https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/16.08.2023/Fizyka.7-9%20kl.Kreminskyy.ta.in.16.08.2023.pdf)
- [Chemistry, grades 7–9 — Hryhorovych (2023)](https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/Khimiya.7-9.klas.Hryhorovych.29.12.2023.pdf)
- [Biology, grades 7–9 — Sobol (2023)](https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/Navchalni.prohramy/2023/Model.navch.prohr.5-9.klas/Pryrodnycha.osvitnya.haluz.2023/Biolohiya.7-9.klas.Sobol.26.07.2023.pdf)

The grade 10–11 lists use the 2017 standard-level curricula for [physics](https://mon.gov.ua/static-objects/mon/sites/1/zagalna%20serednya/programy-10-11-klas/2018-2019/fizika-10-11-avtorskij-kolektiv-pid-kerivnicztvom-lokteva-vm.pdf), [chemistry](https://vpu1.inf.ua/pdf/navchProgrami/himiy.pdf) and [biology and ecology](https://vpu1.inf.ua/pdf/navchProgrami/biologiy.pdf). Topic order can differ in other approved curricula.

## Image credits

The lesson includes images from Wikimedia Commons, bundled for offline use:

- Chris (Chrkl), [test tube](https://commons.wikimedia.org/wiki/File:LabEqx%E2%80%93test_tube.svg) and [graduated cylinder](https://commons.wikimedia.org/wiki/File:LabEqx%E2%80%93graduated_cylinder.svg), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The SVGs were converted to PNG; the cylinder is overlaid with an animated liquid level in the app.
- Bartłomiej Bulicz, [laboratory balance](https://commons.wikimedia.org/wiki/File:Laboratory_balance01.jpg), [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/).
