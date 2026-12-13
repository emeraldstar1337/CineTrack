<div align="center">
  <img src="docs/assets/icon.png" alt="CineTrack icon" width="128" height="128" />

  <h1>CineTrack</h1>

  <p>
    Открытый локальный трекер фильмов и сериалов для Android в стиле Letterboxd и Material Design 3 Expressive.<br />
    Open-source, local-first Android movie and TV series tracker built with Jetpack Compose and Material 3 Expressive.
  </p>

  <p>
    <a href="https://github.com/emeraldstar1337/CineTrack/releases/latest">
      <img src="https://img.shields.io/github/v/release/emeraldstar1337/CineTrack?label=Release&color=0F9965" alt="Latest Release" />
    </a>
    <a href="https://github.com/emeraldstar1337/CineTrack/actions/workflows/android-ci.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/emeraldstar1337/CineTrack/android-ci.yml?label=Android%20CI" alt="Android CI" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/UI-Material%203%20Expressive-0F9965" alt="Material 3 Expressive" />
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-GPLv3-blue.svg" alt="License GPL v3" />
    </a>
  </p>

  <p>
    <a href="https://github.com/emeraldstar1337/CineTrack/releases/latest"><b>Скачать APK / Download APK</b></a> · <a href="#русский"><b>Русский</b></a> · <a href="#english"><b>English</b></a>
  </p>
</div>

---

<div align="center">
  <table>
    <tr>
      <td align="center"><img src="docs/assets/screenshots/home.png" alt="Home" width="230" /><br /><sub><b>Главная / Home</b></sub></td>
      <td align="center"><img src="docs/assets/screenshots/discover.png" alt="Discover" width="230" /><br /><sub><b>Обзор / Discover</b></sub></td>
      <td align="center"><img src="docs/assets/screenshots/detail.png" alt="Title Detail" width="230" /><br /><sub><b>Карточка фильма / Detail</b></sub></td>
    </tr>
    <tr>
      <td align="center"><img src="docs/assets/screenshots/library.png" alt="Library" width="230" /><br /><sub><b>Библиотека / Library</b></sub></td>
      <td align="center"><img src="docs/assets/screenshots/diary.png" alt="Diary" width="230" /><br /><sub><b>Дневник / Diary</b></sub></td>
      <td align="center"><img src="docs/assets/screenshots/settings.png" alt="Settings" width="230" /><br /><sub><b>Настройки / Settings</b></sub></td>
    </tr>
  </table>
</div>

---

<a id="русский"></a>

## Русский

**CineTrack** хранит весь ваш кинодневник локально на телефоне в SQLite (Room). Приложение работает без аккаунтов, облачной синхронизации, рекламы, телеметрии и Google Play Services.

### Возможности

- Оценки с шагом ползвезды (`0.5`–`5.0 ★`), отметка «Любимое», личные рецензии, теги просмотров (`#IMAX`, `#кинотеатр`, `#с друзьями`), дата просмотра, пересмотры и хронологическая лента дневника по месяцам.
- Локальный поиск по библиотеке (название, оригинал, режиссёр, актёры, отзывы и `#теги`) и фильтрация по статусам, рейтингу и тегам.
- Пользовательские списки и коллекции (как в Letterboxd): коллаж из 4 постеров, описание, опциональный нумерованный топ (`1, 2, 3…`), изменение порядка и добавление тайтлов прямо со страницы фильма.
- Статусы просмотра («В планах», «Смотрю сейчас», «Просмотрено», «Брошено»), кнопка `+1 Ep` с переходом на следующий сезон, выбор сезона и серии, раскрываемый чеклист серий с отметкой целого сезона, волнистый индикатор прогресса и отмена в Snackbar.
- Кликабельные жанры, режиссёры и актёры с просмотром фильмографии и подборок, а также карусель похожих тайтлов на странице фильма.
- Экран «Киноитоги и статистика» с фильтром по годам или за всё время: общее время просмотра в часах и днях, график активности по месяцам, топ жанров, режиссёров, актёров и любимых десятилетий.
- Карточка отзыва для шаринга (PNG `1080×1440`) в динамических цветах постера с оценкой, сердечком, цитатой из отзыва и датой просмотра.
- Три источника каталога с выбором в настройках («Авто / Кинопоиск / TMDB / Cinemeta»): встроенный **Cinemeta** без ключа, **Kinopoisk Unofficial API** (работает в РФ без VPN, русские описания, постеры, актёры, сезоны и похожие фильмы) и опциональный **TMDB API**.
- Импорт CSV-файлов из **Letterboxd** (`watched.csv`, `ratings.csv`, `diary.csv`, `watchlist.csv`) с дедупликацией и сохранением существующих метаданных.
- Экспорт и импорт всей библиотеки, списков, тегов и дневника в JSON-файл (схема v2 с обратной совместимостью v1) через проводник или буфер обмена. API-ключи в экспорт никогда не попадают.
- Динамическая цветовая схема на странице фильма по цветам постера с проверкой контрастности WCAG, русский и английский языки, Material You (Android 12+) и адаптивная иконка Android 13+ Monochrome.

### Дизайн Material 3 Expressive

Интерфейс построен на Jetpack Compose и `material3` 1.5.0 (`MaterialExpressiveTheme` с `MotionScheme.expressive()`):

- Адаптивная навигация: `ShortNavigationBar` на телефонах и средних экранах, `NavigationRail` на планшетах (`>= 840dp`).
- Компоненты M3E: `SplitButtonLayout` для статусов просмотра, связные группы `FilledTonalToggleButton`, морфинг кнопки избранного, `LinearWavyProgressIndicator` для прогресса серий, `LoadingIndicator`, форма `MaterialShapes.Cookie7Sided` для аватара профиля и сегментированные списки настроек.

### Архитектура

```mermaid
flowchart LR
    UI["Compose UI (M3 Expressive)"] --> VM["ViewModels (StateFlow)"]
    VM --> Lib["LibraryRepository"]
    VM --> Cat["CatalogRepository"]
    Lib --> Room["Room SQLite v2 (media_items, diary_entries, custom_lists)"]
    VM --> Prefs["DataStore Preferences"]
    VM --> Backup["BackupManager (JSON v2) + Letterboxd CSV"]
    Backup --> Room
    Cat --> KP["Kinopoisk Unofficial API (РФ без VPN, BYOK)"]
    Cat --> TMDB["TMDB API v3 (опционально BYOK)"]
    Cat --> Cinemeta["Cinemeta API (по умолчанию, без ключа)"]
    UI --> Coil["Coil 3 + OkHttp кеш постеров"]
```

### Работа в РФ без VPN (Kinopoisk Unofficial API)

В репозитории и приложении нет встроенных API-ключей. Если Cinemeta и TMDB недоступны без VPN:

1. Зарегистрируйтесь на [kinopoiskapiunofficial.tech](https://kinopoiskapiunofficial.tech) и получите бесплатный ключ (500 запросов в день).
2. Откройте **Настройки > Метаданные и постеры > API-ключ Kinopoisk Unofficial** и вставьте `X-API-KEY`.
3. Нажмите «Проверить» в диалоге и выберите источник **Авто** или **Кинопоиск**. Ключ хранится только локально в DataStore и исключён из JSON-бэкапов.

Для TMDB аналогично поддерживаются v3 API-ключ и v4 Read Access Token.

### Сборка и запуск тестов

Требования: **JDK 17**, **Android SDK Platform 37** (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`), Gradle 9.3.1 (через `./gradlew`).

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```

Готовые APK появляются в `app/build/outputs/apk/debug/` и `app/build/outputs/apk/release/`.

### Формат резервной копии (JSON v2)

```json
{
  "schemaVersion": 2,
  "app": "CineTrack",
  "exportedAt": "2026-12-13T12:00:00Z",
  "profileName": "Киноман",
  "items": [],
  "diaryEntries": [],
  "customLists": []
}
```

Импорт поддерживает как v2, так и старые бэкапы v1. В режиме объединения сохраняется более свежая версия карточки по `updatedAtEpochMillis`, а записи дневника и списки дедуплицируются.

### Приватность и лицензия

CineTrack не требует регистрации, не собирает аналитику и не использует Google Play Services или Firebase. Метаданные загружаются из Cinemeta и опционально из Kinopoisk Unofficial или TMDB; проект не аффилирован с Кинопоиском, TMDB и Letterboxd.

Распространяется под лицензией **GNU General Public License v3.0**. Полный текст доступен в файле [LICENSE](LICENSE).

---

<a id="english"></a>

## English

**CineTrack** is a local-first Android app for logging films and tracking TV series. All library data, watch diary entries, and custom lists stay in local SQLite (Room) with no accounts, no cloud sync, no ads, no telemetry, and no Google Play Services.

### Features

- Rate titles on a `0.5`–`5.0 ★` half-star scale, mark favorites, write reviews, attach diary tags (`#IMAX`, `#cinema`, `#with friends`), pick watch dates, log rewatches, and browse a monthly Diary timeline.
- Search your local library across titles, original titles, directors, cast, reviews, and `#tags`, and filter by status, rating, or tag.
- Create custom Letterboxd-style lists with 4-poster collage previews, optional numbered rankings (`1, 2, 3…`), item reordering, and one-tap assignment from any detail page.
- Track Watchlist, Watching, Watched, and Dropped states, advance with `+1 Ep` and Undo, expand a per-season episode checklist (with season batch toggle), and follow progress on a wavy progress bar.
- Tap any genre, director, or cast member to browse related titles and filmographies, plus explore a Similar Titles carousel at the bottom of detail pages.
- Open Year in Review & Stats from Home to inspect total watch time (hours and days), monthly watch activity, top genres, top directors, most watched cast, and favorite release decades by year or all time.
- Export any title review as a `1080×1440` PNG share card rendered in the film's extracted dynamic color palette via Android's share sheet.
- Choose between three catalog providers (**Auto / Kinopoisk / TMDB / Cinemeta**): built-in **Cinemeta** with no key required, **Kinopoisk Unofficial API** (accessible in Russia without VPN, 500 free req/day BYOK), and optional **TMDB API**.
- Import standard **Letterboxd CSV** exports (`watched.csv`, `ratings.csv`, `diary.csv`, `watchlist.csv`) locally with deduplication and existing-item matching.
- Back up and restore your full library, diary tags, episode checklist state, and custom lists as versioned JSON (v2 with v1 backward compatibility); API keys are never exported.
- Dynamic poster-tinted Material 3 color schemes with WCAG contrast checks, English and Russian UI, Material You (Android 12+), and Android 13+ Monochrome icon support.

### Material 3 Expressive UI

Built with Kotlin, Jetpack Compose, and `material3` 1.5.0 (`MaterialExpressiveTheme` with `MotionScheme.expressive()`):

- Adaptive navigation switches between `ShortNavigationBar` on phones/tablets and a leading `NavigationRail` on expanded screens (`>= 840dp`).
- Components include `SplitButtonLayout` for watch status actions, connected `FilledTonalToggleButton` filter groups, shape-morphing favorite toggles, `LinearWavyProgressIndicator` for episode progress, `LoadingIndicator`, `MaterialShapes.Cookie7Sided` for the profile avatar, and segmented settings rows.

### Build and test

Requirements: **JDK 17**, **Android SDK Platform 37** (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`), and Gradle 9.3.1 (via `./gradlew`).

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```

Built APKs are placed in `app/build/outputs/apk/debug/` and `app/build/outputs/apk/release/`.

### Optional API keys (Kinopoisk Unofficial & TMDB)

CineTrack ships with no embedded credentials.

For **Kinopoisk Unofficial API** (works in Russia without VPN), register for a free token (500 requests/day) at [kinopoiskapiunofficial.tech](https://kinopoiskapiunofficial.tech), paste `X-API-KEY` under **Settings > Metadata & posters > Kinopoisk Unofficial API key**, and verify it inline with **Test key**.

For **TMDB**, paste a free TMDB v3 token or v4 Read Access Token under **Settings > Metadata & posters > TMDB API key**.

All credentials stay strictly in local DataStore preferences and are excluded from JSON backups.

### Privacy and license

CineTrack runs locally with no accounts, no analytics, and no proprietary Google Play Services dependencies. Catalog metadata comes from Cinemeta and optional user-configured Kinopoisk Unofficial or TMDB requests. CineTrack is not endorsed or certified by Kinopoisk, TMDB, or Letterboxd.

Licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for details.
