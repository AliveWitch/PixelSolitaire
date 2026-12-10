# Pixel Solitaire

Android-приложение с пасьянсом «Косынка» в пиксельном стиле.

## Что умеет приложение

- раздаёт 52 карты на семь столбцов и четыре базовые стопки;
- проверяет правила хода: чередование цветов, уменьшение достоинства, король в пустой столбец;
- считает ходы и время, показывает прогресс на игровом экране;
- позволяет отменить последний ход;
- подсказывает возможный ход: первая подсказка в партии бесплатна, следующие показываются после короткой рекламы;
- сохраняет партию при выходе и продолжает её с того же места;
- ведёт статистику партий и серию побед;
- предлагает ежедневное задание с одинаковым для всех раскладом;
- автоматически собирает открытые карты в базовые стопки;
- показывает победу, когда все карты собраны в базовые стопки;
- работает офлайн: если реклама недоступна, партия и подсказки продолжают работать.

## Экраны

| Экран | Назначение |
|---|---|
| `MainActivity` | Главное меню: новая игра, продолжение, задание дня, правила, статистика, настройки |
| `GameActivity` | Игровое поле, колода, сброс, базовые стопки, таймер и кнопки |
| `RulesActivity` | Правила игры |
| `StatsActivity` | Статистика партий и ежедневных заданий |
| `SettingsActivity` | Режим раздачи и сброс статистики |

## Управление

- **Обычный клик:** выберите карту или последовательность, затем кликните по месту назначения.
- **Долгое нажатие:** перетаскивание карты в другой столбец или базу.
- **«Отмена»** на игровом экране возвращает предыдущее состояние партии.
- **«Новая игра»** создаёт новую раздачу.
- **«Продолжить»** в меню открывает сохранённую партию.

## Технологии

- Kotlin, Android SDK (minSdk 24, targetSdk 37);
- AndroidX, Material, AppCompat, ViewBinding, ViewModel;
- Gradle Kotlin DSL, Android Gradle Plugin 9.4.1;
- `SharedPreferences` для сохранения партии;
- Yandex Mobile Ads (межстраничная реклама между партиями и реклама за подсказки);
- VectorDrawable для карт и иконок;
- шрифт Medeo Pixel.

## Как запустить

1. Откройте папку проекта в Android Studio (Studio 2024.1+).
2. Дождитесь синхронизации Gradle.
3. Запустите конфигурацию `app` на эмуляторе или физическом устройстве с Android 7.0 и новее.

Из командной строки в корне проекта:

```powershell
.\gradlew assembleDebug
```

Готовый APK: `app/build/outputs/apk/debug/app-debug.apk`. Для публикации в репозитории копия лежит в `apk/app-debug.apk`, а архив исходников — `PixelSolitaire_project.zip`.

## Сборка release

Для debug используются демонстрационные блоки Яндекса `demo-interstitial-yandex` и `demo-rewarded-yandex`. Для release передайте боевые ID блоков:

```powershell
.\gradlew assembleRelease -PyandexInterstitialAdUnitId=R-M-XXXXXX-Y -PyandexRewardedAdUnitId=R-M-XXXXXX-Y
```

Без этих параметров release собирается без рекламы (пустые ID), чтобы в магазин случайно не попал демоблок.

Для публикации нужен собственный ключ подписи. Создайте его один раз в корне проекта и сохраните пароли в надёжном месте — потеря ключа не позволит выпускать обновления:

```powershell
keytool -genkeypair -v -keystore pixelsolitaire-release.jks -alias pixelsolitaire -keyalg RSA -keysize 2048 -validity 10000
```

Затем скопируйте `keystore.properties.example` в `keystore.properties` и укажите путь к ключу, пароли и alias. Файлы `keystore.properties`, `*.jks` и `*.keystore` исключены из Git.

Сборка:

```powershell
.\gradlew assembleRelease
```

Готовый APK: `app/build/outputs/apk/release/app-release.apk`. В release включены R8, обфускация и удаление неиспользуемых ресурсов; карта обфускации сохраняется в `app/build/outputs/mapping/release/mapping.txt` — её нужно хранить для разбора стектрейсов. Без `keystore.properties` собирается неподписанный `app-release-unsigned.apk`.

Перед публикацией release-сборку проверяют на устройстве: R8 может удалить код, который используется только через reflection. В этом проекте reflection нет, но проверка всё равно обязательна.

## Публикация в RuStore

- `applicationId`: `ru.alivewitch.pixelsolitaire`; `versionCode = 1`, `versionName = "1.0.0"`.
- Иконка 512×512 без прозрачных краёв: `store/icon_512.png`.
- Скриншоты 720×1280: `store/screenshots/` (меню, игра, правила).
- Тексты карточки, теги и чек-лист: `store/listing.md`.
- Политика конфиденциальности: `docs/privacy.html`. Для RuStore нужна публичная ссылка — включите GitHub Pages в настройках репозитория (Settings → Pages → Deploy from a branch → `main` / `docs`).

Подробный план публикации, монетизации и защиты кода обсуждался отдельно. В коде подключён Yandex Mobile Ads: используются разрешения `INTERNET` и `ACCESS_NETWORK_STATE`, межстраничная реклама показывается только между партиями, а реклама за вознаграждение — по запросу подсказки.

## Структура проекта

```text
app/src/main/
├── java/com/example/pixelsolitaire/
│   ├── MainActivity.kt          # меню и навигация
│   ├── GameActivity.kt          # игровой экран и обработчики
│   ├── RulesActivity.kt         # правила
│   ├── StatsActivity.kt         # статистика
│   ├── SettingsActivity.kt      # настройки
│   ├── StatsStorage.kt          # статистика в SharedPreferences
│   ├── GameSettingsStorage.kt   # настройки партии
│   ├── DailyChallengeStorage.kt # серия ежедневных заданий
│   ├── GameViewModel.kt         # состояние партии, отмена, время
│   ├── GameSaveStorage.kt       # SharedPreferences
│   ├── ads/
│   │   ├── AdsConfig.kt         # ID рекламных блоков и частота показов
│   │   ├── InterstitialAdController.kt  # межстраничная реклама между партиями
│   │   └── RewardedAdController.kt      # реклама за подсказки
│   ├── design/PixelUi.kt        # общие элементы оформления
│   └── game/
│       ├── SolitaireGame.kt     # правила и проверка ходов
│       ├── GameState.kt         # состояние партии
│       ├── GameStateSerializer.kt
│       ├── Deck.kt, Card.kt, Suit.kt
├── res/
│   ├── drawable/                # карты, иконки, фоны (VectorDrawable)
│   ├── font/                    # medeo_pixel_square.ttf
│   ├── layout/                  # разметка экранов и диалогов
│   ├── values/                  # стили, цвета, строки, размеры
│   └── raw/ofl_medeo_pixel.txt  # лицензия шрифта
└── AndroidManifest.xml
```

## Как хранятся данные

Состояние партии сериализуется в строку формата `PS1` (`GameStateSerializer`) и записывается в `SharedPreferences` с именем `game_prefs` при уходе приложения в фон. Отдельным ключом хранится прошедшее время. При победе сохранение удаляется.

История отмены (`undoStack`) живёт только в `GameViewModel`, поэтому после полного перезапуска приложения она пуста. База данных и сервер не используются.

## Оформление и атрибуции

- Карты и иконки: **Pixel Cards by Andrey B.**, лицензия CC BY 4.0, <https://www.figma.com/community/file/1338567317484708249/pixel-cards>.
- Шрифт: **Medeo Pixel by DNF**, лицензия OFL 1.1 (текст лицензии — `app/src/main/res/raw/ofl_medeo_pixel.txt`).

## Проверка

Приложение собрано через `assembleDebug`, проверено `lintDebug` и вручную протестировано на эмуляторе 720×1280: раздача, ходы, отмена, победа, сохранение и продолжение партии. Автоматических тестов в проекте нет.
