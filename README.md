# Pixel Solitaire

Android-приложение с пасьянсом «Косынка» в пиксельном стиле. Проект выполнен как индивидуальный проект по дисциплине **МДК.01.03 «Разработка мобильных приложений»**.

## Что умеет приложение

- раздаёт 52 карты на семь столбцов и четыре базовые стопки;
- проверяет правила хода: чередование цветов, уменьшение достоинства, король в пустой столбец;
- считает ходы и время, показывает прогресс на игровом экране;
- позволяет отменить последний ход;
- сохраняет партию при выходе и продолжает её с того же места;
- показывает победу, когда все карты собраны в базовые стопки;
- работает полностью офлайн.

## Экраны

| Экран | Назначение |
|---|---|
| `MainActivity` | Главное меню: новая игра, продолжение, правила, об авторе |
| `GameActivity` | Игровое поле, колода, сброс, базовые стопки, таймер и кнопки |
| `RulesActivity` | Правила игры |
| `AuthorActivity` | Данные студента, дисциплины и руководителя |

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
- Скриншоты 720×1280: `store/screenshots/` (меню, игра, правила, автор).
- Тексты карточки, теги и чек-лист: `store/listing.md`.
- Политика конфиденциальности: `docs/privacy.html`. Для RuStore нужна публичная ссылка — включите GitHub Pages в настройках репозитория (Settings → Pages → Deploy from a branch → `main` / `docs`).

Подробный план публикации, монетизации и защиты кода обсуждался отдельно; в коде проекта пока нет рекламных SDK и разрешения `INTERNET`.

## Структура проекта

```text
app/src/main/
├── java/com/example/pixelsolitaire/
│   ├── MainActivity.kt          # меню и навигация
│   ├── GameActivity.kt          # игровой экран и обработчики
│   ├── RulesActivity.kt         # правила
│   ├── AuthorActivity.kt        # об авторе
│   ├── GameViewModel.kt         # состояние партии, отмена, время
│   ├── GameSaveStorage.kt       # SharedPreferences
│   ├── design/PixelUi.kt        # общие элементы оформления
│   └── game/
│       ├── SolitaireGame.kt     # правила и проверка ходов
│       ├── GameState.kt         # состояние партии
│       ├── GameStateSerializer.kt
│       ├── Deck.kt, Card.kt, Suit.kt
├── res/
│   ├── drawable/                # карты, иконки, фоны (VectorDrawable)
│   ├── font/                    # medeo_pixel_square.ttf
│   ├── layout/                  # разметка четырёх экранов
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
