# FlashCatch for Sony α6500

[Download APK](https://github.com/dykomenko/FlashCatch/releases/latest) · [Инструкция на русском](docs/guide.ru.md) · [Report an issue](https://github.com/dykomenko/FlashCatch/issues)

Detect sudden increases in brightness and trigger a photo. The optional Live View buffer saves up to eight earlier preview JPEGs and the triggering frame. In the original photo modes, full-resolution capture starts after detection. Brief flashes can be missed. Try the included offline FlashCatch-test.html on a monitor.

**Experimental.** Targets Sony ILCE-6500 with PlayMemories Camera Apps. The interface is in Russian. Desktop tests cover the app logic. Camera operation still needs field verification. Try a short test before relying on it.

## Shutter and storage in 0.3.1

All modes that trigger a photo require the camera to confirm Silent Shooting before starting and before every exposure. Press **Up** if the UI reports that Silent Shooting is off, then press **Center** to start after confirmation. Buffer-only mode issues no shutter command. FlashCatch adds no sound.

In buffer + photo mode, JPEG buffer writing waits for the full-size photo confirmation. If the preview write fails, the detector remains armed for the next event. In buffer-only mode, three consecutive events without a single saved JPEG stop monitoring. The SD indicator reports the failing operation.

<img src="docs/photo-locked.png" alt="Photo trigger blocked until the camera confirms Silent Shooting" width="70%">

## RAW β

Select single drive and RAW only on the camera. Use Fn to reach **RAW β**. If silent shooting is off, press **Up** to request it. Press **Center** once the camera confirms it. The first three exposures establish the baseline. Each subsequent exposure is metered using a reduced rendering of that frame. FlashCatch requests an ARW file only for a brightness jump. There are gaps between exposures.

The RAW mode requires a fresh positive Silent Shooting status before every shot. EFCS alone is insufficient. A missing, unsupported or disabled status blocks capture. Hardware behavior, the native RAW pipeline and ARW output have not been verified on an α6500. See the [Sony Silent Shooting notes](https://helpguide.sony.net/ilc/1640/v1/en/contents/TP0001306070.html).

<img src="docs/raw-locked.png" alt="RAW locked because silent shooting is off" width="48%">
<img src="docs/raw.png" alt="RAW exposure and saved ARW count" width="48%">

<img src="docs/test.png" alt="FlashCatch test" width="48%">
<img src="docs/armed.png" alt="FlashCatch armed" width="48%">

*Simulated camera screens from the desktop tests.*

## Find it in PMCA-RE Reloaded

Open **Settings → App and plugin sources → Search GitHub** and add `dykomenko/FlashCatch`. You can also paste that identifier directly into the repository field. Open **Applications** to find FlashCatch. See [PMCA-RE Reloaded documentation](https://github.com/masterflai/pmca-re-reloaded/blob/main/docs/app-sources.md) for how sources work.

## На русском

Детектор молний и световых вспышек. В режиме «Проба» нажмите Fn для выбора режима. «Только буфер» сохраняет кадры предпросмотра без спуска. Во всех режимах со спуском нужна подтверждённая бесшумная съёмка. Если она выключена, нажмите ↑ и дождитесь подтверждения. Центр колеса запускает наблюдение. В режиме **RAW β** первые три экспозиции задают фон. При скачке яркости приложение запрашивает запись именно этого кадра в ARW. На корпусе α6500 это ещё предстоит проверить.

В PMCA-RE Reloaded откройте **Параметры → Источники приложений и плагинов → Искать на GitHub**. Выберите `dykomenko/FlashCatch` или введите это имя вручную и нажмите **Добавить источник**. Приложение появится в разделе **Приложения**. Перед основной съёмкой проверьте работу на короткой серии.

## Build and verification

Run `./build.ps1 -Jdk 'C:\path\to\jdk-17' -Sdk 'C:\path\to\sdk'` in PowerShell with Android SDK Platform 34 and Build Tools 34.0.0. It runs desktop tests and signs a local build. Keep the signing directory private. Self-signed builds use a different key from published APKs. Camera API stubs from [OpenMemories-Framework](https://github.com/ma1co/OpenMemories-Framework) are used only at compile time. See [third-party notices](lib/).

| Package | Signing certificate SHA-256 |
| --- | --- |
| dev.dykomenko.flashcatch | `f1bb3939d4ca84756f3d2f87cab8bcfc3c42851b6251d737c8ff9d9295e96c02` |

The build runs the RAW session and shutter checks on a simulated camera. These tests substitute the hardware and image processing APIs. The simulation classes are excluded from the APK.

For bug reports, include camera model, firmware, app version and steps to reproduce. Omit serial numbers and private images.

[Another camera app by dykomenko · FrameStep](https://github.com/dykomenko/FrameStep)
