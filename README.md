# Naochno

Naochno is an offline Android app for teaching science in Ukrainian. Its landscape interface is designed for phones, tablets and interactive whiteboards.

The prototype lets you browse physics, chemistry and biology topics for grades 7–11. The first chemistry topic for grade 7, **«Хімія. Перші кроки»**, opens as a tap-through lesson with illustrations and a simple animation.

## Current status

This is an early prototype. The topic lists are available, but only the first grade 7 chemistry lesson is implemented. The chemistry sandbox includes a searchable library, draggable particles, a movable and zoomable workspace, a trash target, virtual assembly and educational reaction models. It does not predict arbitrary reactions. The physics sandbox now includes thirteen laboratory MVPs: circuits, optics, mechanics, fluids, electrostatics, magnetism, thermal physics, waves, gravity, atomic physics, nuclear decay, relativity and measurement. They share a native workspace, editable presets, SI-aware inspector, undo/redo, plots and named local scenes. These are explicitly bounded educational models, not universal solvers. The biology sandbox and remaining lessons are unavailable. The first lesson introduces the topic; it does not yet cover all recommended practical activities in depth.

Lessons work offline. An internet connection is needed to check for and download updates from GitHub. The app uses native Android Views, is built with Java, and requires Android 6.0 (API 23) or later.

## Download

Download the APK from [GitHub Releases](../../releases). The current APK is a debug build intended for testing. Android may ask you to allow installation from your file manager or browser.

## Updates

The app checks the latest GitHub release when opened. You can also tap **Оновлення** on the home screen. If a newer version is available, the app downloads its APK, verifies its SHA-256 digest against GitHub release metadata, and opens the Android installer. Android asks for confirmation and may require permission to install updates from Naochno.

The app also checks for updates periodically in the background and sends a notification when a new version is available. On Android 13 and later, notifications require permission. The system determines the exact check time, so notifications may be delayed.

An app version without this feature must first be updated manually. Published updates must keep the same Android signing key as the installed app. A separately built debug APK generally uses a different key and cannot update this release without uninstalling it first.

For each release, use a matching version tag and APK name, such as `v0.11.5` and `naochno-0.11.5.apk`, plus the APK's SHA-256 checksum. The app reads the latest non-prerelease GitHub release and requires the asset's SHA-256 digest.

## Build

Install JDK 17 and Android SDK Platform 35 with Build Tools 35.0.0, then run:

```sh
./gradlew assembleDebug testDebugUnitTest
```

The APK will be at `app/build/outputs/apk/debug/app-debug.apk`. You can also open the project in Android Studio. The interface is in Ukrainian.

## Physics workspace

Open **Пісочниця → Фізика** for the shared workspace, then choose a ready **Досліди** scene or add instruments from multiple sections. Both optical and circuit lamps can illuminate optical instruments; an optical lamp may also be wired into a DC circuit. Use **Кріплення** to connect a mechanical spring or body to a device from another section. The shared sample combines a circuit lamp, prism and a spring-mounted lens. Saved experiments keep these connections. Individual physical models retain their documented limits; objects do not automatically model every possible physical interaction. A suspended device is modelled as a 1 kg point body; a rigid attachment does not add mass. Lamp brightness is illustrative. Use **Ще → Масштаб поля** to switch between laboratory, measurement and astronomical scales.

Implementation boundaries and APIs are documented in [PHYSICS_API.md](docs/PHYSICS_API.md); [completion report](docs/physics/COMPLETION.md) records implemented models, exclusions, validation and screenshots.

## Chemistry sandbox catalog

The offline [chemistry dataset](app/src/main/resources/ua/naochno/app/naochno_chemistry.json) supplied for this project contains 260 substances and 116 educational equations. The sandbox matches complete reactant multisets by substance ID and exact coefficients, so isomers with identical formulas remain distinct. Eighteen compatible equations from the earlier sourced catalog are kept separately in [supplemental_reactions.json](app/src/main/resources/ua/naochno/app/supplemental_reactions.json).

The [molecular structure resource](app/src/main/resources/ua/naochno/app/molecular_structures.json) bundles connectivity, explicit hydrogens and schematic 2D coordinates for 111 catalog entries. The PubChem PUG REST layouts are chemical drawings. Measured bond lengths, angles and 3D conformers require separate data. The water drawing uses a 104.5° H–O–H angle from the NIST experimental geometry database. Regenerate the resource with `python3 tools/generate-molecular-structures.py`. [PubChem structure documentation](https://pubchem.ncbi.nlm.nih.gov/docs/structures) · [NIST water bond angle](https://cccbdb.nist.gov/listangleexp3x.asp?bi=32&descript=aHOH&mi=3)

The [crystal structure resource](app/src/main/resources/ua/naochno/app/crystal_structures.json) contains 95 unit cells from the [Crystallography Open Database](https://www.crystallography.net/cod/) (CC0; cite original authors). Dotted lines indicate nearest neighbours, not necessarily covalent bonds. Generate with `python3 tools/generate-crystal-structures.py` using gemmi and requests.

The [ion scheme resource](app/src/main/resources/ua/naochno/app/ionic_schemes.json) contains 126 schematic ion combinations built from sourced ion records. It is shown for salts where available; ion positions are illustrative and do not establish a liquid state. Some formal ionic depictions do not reproduce a solid’s bonding. Generate with `python3 tools/generate-ionic-schemes.py` followed by `python3 tools/generate-formal-ions.py`. The resources provide a depiction for every entry in the catalog, including phase-specific or schematic models where appropriate. `tools/structure-catalog.json` lists the source used for each entry.

Virtual assembly models particles and their compositions. Reaction conditions and atomic rearrangements are simplified for classroom use. Only catalogued equations are matched.

Run `./gradlew testDebugUnitTest` to check the import, identity, stoichiometry and atom balance.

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
