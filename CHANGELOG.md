# CHANGELOG — CrunchAI

История изменений проекта по этапам практики.

## [1.0.0] — 2026-12-16
### Добавлено
- Подписанная release-сборка `1.0.0`: R8 и shrink resources, иконка с котёнком и миской.
- Сборка APK по тегу `v*` в `.github/workflows/android-release.yml`.
- QR-код на страницу скачивания: `docs/release-download-qr.png`.

## [v1.0-rc] — 2026-11-24
### Добавлено (Тестирование и Покрытие)
- Полноценный набор Unit-тестов для всех Use Cases (`domain`), ViewModels (`presentation`), мапперов и сетевых перехватчиков (`data`).
- Набор Compose UI тестов (`ScreensUiTest`) для всех 8 экранов приложения.
- Документация тестирования `docs/25-app-testing.docx` (Тест-план, 15 тест-кейсов, Матрица трассировки, 3 Баг-репорта).
- Интеграция отчётов покрытия Kover (`./gradlew koverHtmlReport`).
- Настроен GitHub Actions CI workflow в `.github/workflows/ci.yml`.

### Исправлено
- Оптимизирован отсчёт таймера сопряжения в `PairingViewModel` для корректной работы виртуального времени тестов.
- Исправлена отмена бесконечной анимации волн в `StationViewModel` при остановке прослушивания.
- Исправлена аннотация `@OptIn(ExperimentalLayoutApi::class)` в `FoodAnalysisScreen`.
- Включён флаг `android:usesCleartextTraffic="true"` для локального тестирования сетевого API.

## [v0.9-mvp] — 2026-11-24
### Добавлено (Разработка Android Приложения)
- Архитектура Clean Architecture + MVVM на Jetpack Compose в 4 модулях (`:domain`, `:data`, `:presentation`, `:app`).
- Внедрение зависимостей Hilt DI (`@HiltAndroidApp`, `@HiltViewModel`).
- Офлайн-кэширование на базе Room DB (`AppDatabase`) и DataStore Preferences.
- Интеграция аппаратных датчиков: `AudioRecordRecorder` (микрофон), `CameraXPhotoCapturer` (камера), `TfLiteSoundClassifier` (YAMNet AI классификация).
- Поддержка 2-панельной верстки (Two-Pane) для планшетов и альбомной ориентации (`WindowSizeClass`).
- Централизованная обработка ошибок с поддержкой оффлайн-режима и кнопками «Повторить».

## [v0.3-backend] — 2026-11-24
### Добавлено (Серверная часть)
- REST API бэкенд на Python (FastAPI + Cloud Firestore / Emulator).
- ИИ-интеграция анализа составов кормов и рекомендаций через Gemini AI.
- Ограничение частоты запросов (Rate Limiting 120 req/min) и логирование.
- OpenAPI спецификация `server/openapi.yaml`.
- 10+ юнит-тестов сервера в `server/test/`.

## [v0.2-design] — 2026-11-24
### Добавлено (Дизайн и Архитектура)
- Дизайн-система CrunchAi в Figma (палитра, шрифты, базовые компоненты).
- Макеты всех экранов со всеми 6 состояниями (Loading, Content, Empty, Error, Offline, Rationale).
- Документация архитектуры `docs/04-architecture.docx` и дизайн-системы `docs/05-design-system.docx`.

## [v0.1-spec] — 2026-11-24
### Добавлено (Идея и ТЗ)
- Карточка идеи и сравнение с аналогами в `docs/01-idea.docx`.
- Техническое задание в `docs/02-tz.docx`.
- Обоснование стека технологий в `docs/03-stack.docx`.
