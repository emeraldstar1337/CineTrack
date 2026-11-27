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
      <img src="https://github.com/emeraldstar1337/CineTrack/actions/workflows/android-ci.yml/badge.svg" alt="Android CI" />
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

- Оценки с шагом ползвезды (`0.5`–`5.0 ★`), отметка «Любимое», личные заметки и рецензии, дата просмотра, пересмотры и хронологическая лента дневника по месяцам.
- Статусы просмотра («В планах», «Смотрю сейчас», «Просмотрено», «Брошено»), кнопка `+1 Ep` с автоматическим переходом на следующий сезон, выбор сезона и серии, волнистый индикатор прогресса и отмена действия в Snackbar.
- Главный экран со статистикой по фильмам, сериалам, эпизодам и избранному, кликабельной гистограммой оценок по 10 шагам, каруселью «Продолжаю смотреть» и сеткой недавно просмотренного.
- Поиск, популярные фильмы, сериалы, списки серий и постеры работают сразу после установки через **Cinemeta** (`v3-cinemeta.strem.io` и `images.metahub.space`) без регистрации и API-ключей.
- При желании в настройках можно указать свой бесплатный TMDB API v3 или v4 Bearer Token для русских описаний и постеров (с автоматическим откатом на Cinemeta при ошибке сети).
- При открытии страницы фильма или сериала палитра экрана адаптируется под доминирующие цвета его постера с проверкой контрастности текста по WCAG.
- Экспорт и импорт всей библиотеки и дневника в JSON-файл через системный проводник (SAF) или буфер обмена в режимах «Объединить» (сохраняет более свежие правки) и «Заменить всё». Ключ TMDB в экспорт никогда не попадает.
- Русский и английский интерфейсы, системная / тёмная / светлая темы, Material You (Android 12+), резервная палитра *Cinema Emerald & Amber* и адаптивная иконка с поддержкой Android 13+ Monochrome.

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
    Lib --> Room["Room SQLite (media_items, diary_entries)"]
    VM --> Prefs["DataStore Preferences"]
    VM --> Backup["BackupManager (JSON v1)"]
    Backup --> Room
    Cat --> Cinemeta["Cinemeta API (по умолчанию, без ключа)"]
    Cat --> TMDB["TMDB API v3 (опционально BYOK)"]
    UI --> Coil["Coil 3 + OkHttp кеш постеров"]
```

### Сборка и запуск тестов

Требования: **JDK 17**, **Android SDK Platform 37** (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`), Gradle 9.3.1 (через `./gradlew`).

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
```

Готовые APK появляются в `app/build/outputs/apk/debug/` и `app/build/outputs/apk/release/`.

### Настройка TMDB (необязательно)

В репозитории и приложении нет встроенных API-ключей. Чтобы получать описания и постеры на русском языке из TMDB:

1. Получите бесплатный ключ на [themoviedb.org](https://www.themoviedb.org/).
2. Откройте **Настройки > Метаданные и постеры > API-ключ TMDB** и вставьте v3 API-ключ или v4 Read Access Token.
3. Проверьте ключ кнопкой «Проверить» прямо в диалоге. Ключ хранится только локально в DataStore и исключён из JSON-бэкапов.

### Формат резервной копии (JSON v1)

```json
{
  "schemaVersion": 1,
  "app": "CineTrack",
  "exportedAt": "2026-11-27T12:00:00Z",
  "profileName": "Киноман",
  "items": [],
  "diaryEntries": []
}
```

При импорте в режиме объединения сравнивается `updatedAtEpochMillis` (остаётся более новая версия карточки), а записи дневника дедуплицируются по `(mediaId, watchedDateEpochDay, createdAtEpochMillis)`.

### Приватность и лицензия

CineTrack не требует регистрации, не собирает аналитику и не использует Google Play Services или Firebase. Метаданные загружаются из Cinemeta и опционально из TMDB; проект не аффилирован с TMDB и Letterboxd.

Распространяется под лицензией **GNU General Public License v3.0**. Полный текст доступен в файле [LICENSE](LICENSE).

---

<a id="english"></a>

## English

**CineTrack** is a local-first Android app for logging films and tracking TV series. All library data and watch diary entries stay in local SQLite (Room) with no accounts, no cloud sync, no ads, no telemetry, and no Google Play Services.

### Features

- Rate titles on a `0.5`–`5.0 ★` half-star scale, mark favorites, write personal reviews, pick watch dates, log rewatches, and browse a monthly Diary timeline.
- Track Watchlist, Watching, Watched, and Dropped states, tap `+1 Ep` with automatic season rollover and Snackbar Undo, pick any season or episode, and follow progress with a wavy progress bar.
- Check watch totals for films, series, episodes, and favorites on the Home screen alongside a clickable 10-bucket rating histogram, a Continue Watching carousel, and a Recently Logged poster grid.
- Browse popular titles, search movies and series, and load episode lists right after install via **Cinemeta** (`v3-cinemeta.strem.io` and `images.metahub.space`) with no credentials required.
- Enter your own free TMDB v3 API token or v4 Read Access Token in Settings for localized Russian metadata and posters, with automatic fallback to Cinemeta if TMDB fails.
- Opening a movie or series detail screen extracts a palette from its poster artwork and applies a WCAG contrast-checked Material 3 color scheme for that page.
- Export and import your full library and watch diary as versioned JSON via Android's file picker (SAF) or clipboard with Merge (keeps newer edits) and Replace All modes; TMDB credentials are never exported.
- Switch between English and Russian UI, System / Dark / Light themes, Material You dynamic color on Android 12+, a *Cinema Emerald & Amber* fallback palette, and an adaptive launcher icon with Android 13+ monochrome support.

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

### Optional TMDB configuration

CineTrack ships with no embedded credentials. To enable localized metadata and TMDB posters:

1. Register a free account at [themoviedb.org](https://www.themoviedb.org/).
2. Open **Settings > Metadata & posters > TMDB API key** and paste a v3 API token or v4 Read Access Token.
3. Verify it inline with **Test key**. Credentials remain in local DataStore preferences and are excluded from backups.

### Privacy and license

CineTrack runs locally with no accounts, no analytics, and no proprietary Google Play Services dependencies. Catalog metadata comes from Cinemeta and optional user-configured TMDB requests. CineTrack is not endorsed or certified by TMDB or Letterboxd.

Licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for details.
