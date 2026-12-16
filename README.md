# CrunchAI

[![CI](https://github.com/muahf/CrunchAI/actions/workflows/server-tests.yml/badge.svg?branch=develop)](https://github.com/muahf/CrunchAI/actions/workflows/server-tests.yml)
[![Release](https://github.com/muahf/CrunchAI/actions/workflows/android-release.yml/badge.svg)](https://github.com/muahf/CrunchAI/actions/workflows/android-release.yml)

Мобильное приложение для удалённого контроля питания домашнего питомца по звуку и фото. Не требует умных мисок и других приборов: достаточно двух смартфонов.

Версия приложения: **1.0.0** (`versionCode` 1). Иконка — котёнок с миской.

## Проблема

Владельцу важно знать, как питается питомец, пока его нет дома: насколько равномерно он ест и нет ли стресса во время еды. Существующие решения требуют покупки дополнительных устройств (умные кормушки, датчики веса, хабы).

## Целевая аудитория

Владельцы кошек и собак, которым важно здоровье питомца и которые хотят следить за ним удалённо.

## Как это работает

- Первый телефон остаётся дома рядом с миской (**Станция**). **Микрофон** улавливает звуки еды и кашля, **камера** подтверждает, кто у миски, и считывает QR-код сопряжения.
- Второй телефон владельца (**Наблюдатель**) получает аналитику, уведомления и дневник питания в реальном времени.
- Данные синхронизируются через сервер (**сеть**) и анализируются с помощью машинного обучения (YAMNet / ML Kit / Gemini AI).

## Ключевые функции

- **Индекс спокойствия еды** (темп, паузы, оценка от 1 до 10)
- **Сканер состава корма** по фото упаковки (ML Kit + ИИ анализ рисков)
- **Мониторинг звуков** (кашель, поедание, питьё через микрофон)
- **Сопряжение двух устройств** по одноразовому QR-коду
- **Офлайн-режим** (Offline-first на Room DB с подгрузкой при появлении сети)
- **Адаптивный UI** (двухпанельный вид Two-Pane для планшетов и альбомов)
- **Умные уведомления** и фоновая синхронизация (WorkManager + System Notifications)

## Разработка и Архитектура приложения (Clean Architecture + MVVM)

Приложение написано на **Kotlin** с использованием **Jetpack Compose** и Hilt DI по принципам Clean Architecture и многомодульности:

```
CrunchAppAI/
├── domain/            # Модуль на чистом Kotlin (без Android SDK)
│   ├── model/         # Сущности (Pet, Meal, Anomaly, SoundEvent, FoodAnalysis)
│   ├── repository/    # Интерфейсы репозиториев
│   ├── port/          # Интерфейсы датчиков (AudioRecorder, PhotoCapturer, AlertNotifier)
│   └── usecase/       # Бизнес-логика (Use Cases по 1 действию на класс)
│
├── data/              # Реализация работы с данными и аппаратурой
│   ├── local/         # Room DB (Entities, DAOs) + DataStore Preferences
│   ├── remote/        # Retrofit API, DTO, SafeApiCall, ConnectivityInterceptor
│   ├── hardware/      # AudioRecordRecorder, CameraXPhotoCapturer, TfLiteSoundClassifier
│   └── mapper/        # Мапперы (DTO -> Domain, Entity <-> Domain)
│
├── presentation/      # UI на Jetpack Compose
│   ├── auth/          # Экран входа и регистрации
│   ├── home/          # Главный экран с 2-панельным видом (Two-Pane)
│   ├── diary/         # Экран дневника и фильтрации
│   ├── food/          # Экран сканирования и анализа корма
│   ├── monitor/       # Экран прямой трансляции и мониторинга
│   ├── pairing/       # Экран сопряжения по QR-коду (Станция / Наблюдатель)
│   ├── pet/           # Профиль питомца
│   └── station/       # Экран рабочей Станции (запись звука и анимация волн)
│
└── app/               # Application класс, Hilt DI конфигурация, Manifest
```

## Тестирование (Практики 25–27)

- **Unit-тесты (Практика 26)**: 100% покрытие Use Cases (`domain/src/test`), ViewModels (`presentation/src/test`), мапперов и сетевых перехватчиков (`data/src/test`).
- **Отчёт о покрытии (Kover)**: Генерация отчётов покрытия кода командой `./gradlew koverHtmlReport`.
- **UI-тесты (Практика 27)**: Compose UI тесты всех экранов в `presentation/src/androidTest/java/com/crunchai/presentation/ScreensUiTest.kt`.
- **Документация тестирования (Практика 25)**:
  - Тест-план, 15+ тест-кейсов, матрица трассировки и 3 дефекта в `docs/25-app-testing.docx` и `docs/25-app-testing.md`.

## Инструкция по запуску сервера

### 1. Локальный мок-сервер (без внешних зависимостей)
Запустите в корне проекта:
```bash
python CrunchAppAI/mock_server.py
```

### 2. FastAPI бэкенд сервер (Python + Firebase/Firestore)
Из папки `server/`:
```bash
cd server
pip install -r requirements.txt
uvicorn main:app --reload --host 0.0.0.0 --port 8000
```

### 3. Проброс порта на реальный телефон через USB:
```bash
adb reverse tcp:8000 tcp:8000
```

## Release APK

Подписанный APK с R8 собирается локально и по тегу `v*` в GitHub Actions.

Локально, из `CrunchAppAI/`:

```bash
./gradlew :app:assembleRelease
```

Ключ подписи лежит в `keystore/crunchai-release.jks` и описан в `keystore.properties`. Оба файла не коммитятся. В CI те же значения передаются секретами `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

Готовый файл: `CrunchAppAI/app/build/outputs/apk/release/app-release.apk`.

Скачать опубликованную сборку (после тега) можно по QR-коду. Он ведёт на [последний GitHub Release](https://github.com/muahf/CrunchAI/releases/latest).

![QR на скачивание APK](docs/release-download-qr.png)

Release-сборка ходит на тот же адрес API, что и отладочная (`BASE_URL` в `data/build.gradle.kts`). Если ngrok-адрес сменился, его нужно обновить и пересобрать APK.

## Скриншоты и документация

Макеты экранов: `docs/06-screens.docx`. Архитектура: `docs/04-architecture_updated.docx`. Стек: `docs/03-stack_updated.docx`. Тест-план: `docs/25-app-testing.docx`. API: `server/openapi.yaml`.

## Структура репозитория

```
README.md
server/
  auth.py             # Аутентификация и проверка ролей
  gemini_service.py   # ИИ-сервис анализа
  main.py             # FastAPI сервер (REST API)
  openapi.yaml        # OpenAPI спецификация API
  requirements.txt    # Зависимости сервера

docs/
  01-idea.docx        # карточка идеи
  02-tz.docx          # техническое задание
  03-stack.docx       # выбор стека и паттерна
  04-architecture.docx# проектирование архитектуры
  05-design-system.docx # дизайн-система и палитра
  06-screens.docx     # макеты экранов
  08-backend.docx     # бэкенд разработка
  11-server-testing.docx# тестирование бэкенда
  25-app-testing.docx # документация тестирования Android-приложения (Практика 25)
```
