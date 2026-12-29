Markdown

<div align="center">

# 🎮 Dota 2 Rank Widget

**Минималистичный Android-виджет для рабочего стола с живой статистикой из OpenDota API, анимированной медалью ранга и гибкой кастомизацией.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![API](https://img.shields.io/badge/API-OpenDota-FF4655?style=for-the-badge)
![Build](https://img.shields.io/github/actions/workflow/status/poqer999/dota-rank-widget-final/build.yml?style=for-the-badge&label=Build)

</div>

---

## ✨ Возможности

* **Живая статистика (OpenDota API):** автоматическое получение текущего ранга, винрейта и данных игрока без необходимости авторизации.
* **Кастомная анимация медали:**
  * Независимое управление **металлическим бликом** (`enable_medal_shine`) и **плавным покачиванием** (`enable_medal_wobble`).
  * Работает внутри ограничений стандартного `RemoteViews` через связку `ViewFlipper` и оптимизированных XML-анимаций.
* **Гибкая настройка внешнего вида:**
  * Регулировка прозрачности фона (`bg_alpha`).
  * Выбор любимых героев и макетов отображения.
  * Локальное кэширование изображений (`medal.png` / `star.png`) для мгновенной отрисовки без лишних сетевых запросов.
* **Лёгкая сборка:** автоматический билд APK через GitHub Actions.

---

## 📸 Скриншоты

> *Добавь сюда реальные скриншоты с экрана телефона, закинув их в папку `assets/` репозитория.*

| Виджет на рабочем столе | Экран настроек |
| :---: | :---: |
| ![Widget Preview](assets/widget_preview.png) | ![Settings Preview](assets/settings_preview.png) |

---

## 🏗️ Архитектура и ключевые файлы

Проект построен на нативном Android SDK без тяжёлых сторонних зависимостей:

```text
app/src/main/
├── java/.../
│   ├── DotaWidgetProvider.kt   # Ядро виджета: обновление RemoteViews, кэширование, применение флагов анимации
│   └── MainActivity.kt         # Экран настроек: сохранение параметров в SharedPreferences (dota_prefs)
└── res/
    ├── anim/
    │   ├── medal_in.xml        # Анимация появления медали (alpha + rotate)
    │   └── medal_out.xml       # Анимация затухания медали
    └── layout/
        ├── widget_dota.xml     # Разметка самого виджета
        └── activity_main.xml   # Интерфейс настроек

🚀 Установка
Вариант 1: Готовый APK (быстрый старт)

    Перейди во вкладку Actions (или Releases).

    Скачай последний собранный .apk из артефактов успешного билда.

    Установи приложение на Android, открой его, введи свой Steam/OpenDota ID и настрой внешний вид.

    Добавь виджет на рабочий стол через стандартное меню виджетов системы.

Вариант 2: Сборка из исходников
Bash

git clone [https://github.com/poqer999/dota-rank-widget-final.git](https://github.com/poqer999/dota-rank-widget-final.git)
cd dota-rank-widget-final

Открой проект в Android Studio или запусти сборку через Gradle:
Bash

./gradlew assembleDebug

⚙️ Как устроена работа с ограничениями Android (HyperOS / MIUI)

В системных лончерах Android анимации внутри RemoteViews сильно ограничены. В этом проекте проблема решена через:

    Офлайн-кэш картинок — ресурсы медали и звёзд сохраняются локально, чтобы избежать мерцания при каждом обновлении виджета.

    Плавный ViewFlipper — чередование слоёв с настройкой alpha (0.0–1.0) и минимального угла поворота (±1.5°), что убирает двоение и рывки.

🗺️ Roadmap

    [x] Интеграция с OpenDota API и локальный кэш

    [x] Независимые переключатели блеска и покачивания медали

    [ ] Улучшенный двойной металлический блик (drawMedalShine)

    [ ] Сплэш-анимация при открытии настроек

    [ ] Публикация в Google Play Store

📄 Лицензия

Проект распространяется под лицензией MIT. Используй, форкай и дорабатывай под себя.
