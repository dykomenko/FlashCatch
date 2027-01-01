# FlashCatch for Sony α6500

[Download APK](https://github.com/dykomenko/FlashCatch/releases/latest) · [Инструкция на русском](docs/guide.ru.md) · [Report an issue](https://github.com/dykomenko/FlashCatch/issues)

Detect sudden increases in brightness and trigger a photo. The optional Live View buffer saves up to eight earlier preview JPEGs and the triggering frame. Full-resolution capture starts after detection. Brief flashes can be missed. Try the included offline FlashCatch-test.html on a monitor.

**Experimental.** Targets Sony ILCE-6500 with PlayMemories Camera Apps. The interface is in Russian. Desktop tests cover the app logic. Camera operation still needs field verification. Try a short test before relying on it.

<img src="docs/test.png" alt="FlashCatch test" width="48%">
<img src="docs/armed.png" alt="FlashCatch armed" width="48%">

*Simulated camera screens from the desktop tests.*

## Find it in PMCA-RE Reloaded

Open **Settings → App and plugin sources → Search GitHub** and add `dykomenko/FlashCatch`. You can also paste that identifier directly into the repository field. Open **Applications** to find FlashCatch. See [PMCA-RE Reloaded documentation](https://github.com/masterflai/pmca-re-reloaded/blob/main/docs/app-sources.md) for how sources work.

## На русском

Детектор молний и световых вспышек. В режиме «Проба» нажмите Fn для выбора режима. «Только буфер» сохраняет кадры предпросмотра без спуска. «Буфер + фото» дополнительно запускает обычную съёмку. До спуска доступны только JPEG предпросмотра.

В PMCA-RE Reloaded откройте **Параметры → Источники приложений и плагинов → Искать на GitHub**. Выберите `dykomenko/FlashCatch` или введите это имя вручную и нажмите **Добавить источник**. Приложение появится в разделе **Приложения**. Перед основной съёмкой проверьте работу на короткой серии.

## Build and verification

Run `./build.ps1 -Jdk 'C:\path\to\jdk-17' -Sdk 'C:\path\to\sdk'` in PowerShell with Android SDK Platform 34 and Build Tools 34.0.0. It runs desktop tests and signs a local build. Keep the signing directory private. Self-signed builds use a different key from published APKs. Camera API stubs from [OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework) are used only at compile time. See [third-party notices](lib/).

| Package | Signing certificate SHA-256 |
| --- | --- |
| dev.dykomenko.flashcatch | `f1bb3939d4ca84756f3d2f87cab8bcfc3c42851b6251d737c8ff9d9295e96c02` |

For bug reports, include camera model, firmware, app version and steps to reproduce. Omit serial numbers and private images.

[Another camera app by dykomenko · FrameStep](https://github.com/dykomenko/FrameStep)
