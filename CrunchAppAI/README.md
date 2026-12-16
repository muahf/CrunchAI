# CrunchAI — Android Application

Мобильное приложение для удалённого контроля питания домашнего питомца по звуку и фото (Jetpack Compose, Clean Architecture, Kotlin Coroutines, Hilt DI).

## Технологический стек (Stack)

- **Мобильный клиент**: Android (Kotlin, Jetpack Compose, Material 3, Hilt DI, Coroutines & Flow, Room, DataStore, CameraX, AudioRecord).
- **ИИ и Анализ (AI)**: Google Gemini / ML Kit GenAI (мультимодальный анализ фото миски и классификация звуков).
- **Бэкенд и Сервер**: Python (FastAPI / Uvicorn / Mock Server для эмуляции станции и синхронизации).
- **База данных и Сервисы (DB & Backend)**: Supabase / Firebase (облачное хранение медиафайлов, аутентификация и синхронизация).

## Архитектура проекта (Architecture)

Приложение разделено на 4 Gradle-модуля:
- `:domain` — чистая бизнес-логика (сущности, Use Cases, интерфейсы репозиториев и портов аппаратуры). Pure Kotlin без Android SDK.
- `:data` — работа с локальной базой данных Room, DataStore, Retrofit API для Python-сервера, CameraX, AudioRecord, интеграция с Supabase/Firebase.
- `:presentation` — пользовательский интерфейс на Jetpack Compose, ViewModels (StateFlow), адаптивный дизайн (Two-Pane layout).
- `:app` — конфигурация сборки, Application класс, запуск MainActivity.

## Быстрый запуск

1. Запустите локальный Python-сервер:
   ```bash
   python mock_server.py
   ```
2. Если приложение запускается на реальном телефоне по USB:
   ```bash
   adb reverse tcp:8000 tcp:8000
   ```
3. Соберите и запустите приложение через Android Studio или Gradle:
   ```bash
   ./gradlew assembleDebug
   ```

## Тестирование

- **Запуск всех Unit-тестов**:
  ```bash
  ./gradlew test
  ```
- **Генерация отчёта о покрытии (Kover)**:
  ```bash
  ./gradlew koverHtmlReport
  ```
