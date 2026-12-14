# YaKalendar — календарь задач для Android

Учебное Android-приложение «Календарь задач» на Kotlin. Позволяет создавать, редактировать, отмечать выполненными и удалять задачи на конкретные даты, просматривать их в календаре месяца, искать, сортировать и получать локальные напоминания. Все данные хранятся локально (Room/SQLite), без сети и серверной части.

## Функционал

- **Календарь месяца:** сетка дней (Пн–Вс) с переключением месяцев, выделением выбранного дня и зелёной/жёлтой точкой под днями, где есть хотя бы одна задача.
- **Список задач на выбранный день:** отображается под календарём; карточка содержит чекбокс выполнения, название, дату и статус.
- **CRUD-операции:**
  - создание задачи через `FloatingActionButton` (дата подставляется из выбранного дня в календаре);
  - редактирование по нажатию на карточку (та же форма `AddEditTaskActivity`);
  - удаление свайпом влево/вправо с красным фоном, иконкой корзины и диалогом подтверждения;
  - быстрое переключение «Выполнена / Не выполнена» чекбоксом.
- **Валидация:** пустое название не сохраняется, показывается ошибка `TextInputLayout`.
- **Поиск и сортировка:** `SearchView` по названию (по всем датам при активном запросе) и сортировка: по дате и времени, по алфавиту, сначала невыполненные.
- **Тёмная тема:** переключение через диалог настроек (⚙), сохранение выбора в `SharedPreferences`, поддержка светлой/тёмной палитры (`values` / `values-night`) в цветах Яндекса.
- **Локальные напоминания:** `NotificationChannel`, запрос разрешения `POST_NOTIFICATIONS` (Android 13+), планирование через `AlarmManager` (`setExactAndAllowWhileIdle`), отмена при удалении/изменении/выполнении задачи.

## Архитектура

MVVM + Repository:
UI (Activity, RecyclerView Adapters)
↓ StateFlow / Intent
TaskViewModel (TaskListUiState, фильтрация, сортировка)
↓
TaskRepository (CRUD + планирование напоминаний)
↓
TaskDao → AppDatabase (Room / SQLite)


Вспомогательные компоненты:
- `YaKalendarApp` — `Application`, применяет сохранённую тему и создаёт канал уведомлений.
- `ThemeManager` — `SharedPreferences` + `AppCompatDelegate`.
- `ReminderScheduler` — создание канала, планирование/отмена `AlarmManager`, показ уведомления.
- `TaskReminderReceiver` — `BroadcastReceiver` для приёма будильника.
- `TaskAdapter`, `CalendarAdapter` — `ListAdapter` + `DiffUtil`.

## Структура данных

Таблица `tasks` (Room Entity `Task`):
- `id: Long` — первичный ключ (`autoGenerate = true`);
- `title: String` — название;
- `description: String` — описание;
- `date: String` — дата в формате `yyyy-MM-dd`;
- `time: String` — время в формате `HH:mm`;
- `isDone: Boolean` — статус выполнения.

Дата хранится строкой `yyyy-MM-dd`, чтобы:
- сортировка `ORDER BY date` совпадала с хронологической;
- можно было делать `WHERE date = :date` и `WHERE date LIKE :yearMonth || '%'` для отметок в календаре;
- легко парсить в `java.time.LocalDate` и `YearMonth` (при `minSdk = 26`).

## Технологический стек

- Kotlin, Coroutines, Flow (`StateFlow`, `combine`, `flatMapLatest`)
- Room 2.8.5 (KSP)
- Lifecycle 2.8.7 / 2.9.0 (`viewModels()`, `repeatOnLifecycle`)
- Material Components / Material 3 (DayNight)
- `AlarmManager`, `NotificationCompat`, `BroadcastReceiver`
- `java.time` (`LocalDate`, `YearMonth`, `DateTimeFormatter`)

## Требования и сборка

- Android Studio (AGP 9.4.1, встроенная поддержка Kotlin 2.3.10, KSP 2.3.10)
- `minSdk = 26`, `targetSdk = 37`

Шаги сборки:
1. Открыть проект в Android Studio.
2. Дождаться синхронизации Gradle (`Sync Project with Gradle Files`).
3. Выбрать эмулятор/устройство (API 26+) и нажать **Run**.
4. При первом запуске разрешить уведомления (`POST_NOTIFICATIONS` на Android 13+).

Примечание: если после массового изменения XML/ID Android Studio не видит `R`, выполнить `File → Invalidate Caches... → Invalidate and Restart`, затем `Build → Clean Project` и `Assemble Project`.

## Проверка работы напоминаний

1. Создать задачу на текущую дату со временем через 1–2 минуты.
2. Свернуть приложение или заблокировать экран — по достижении времени должно прийти уведомление.
3. Удалить задачу или изменить время / отметить выполненной — прежнее напоминание не сработает.