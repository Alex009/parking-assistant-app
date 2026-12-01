# Firebase Analytics: поведение и удержание

Android и iOS отправляют одинаковые продуктовые события в проект `parking-assistant-e39c1`. Firebase SDK дополнительно собирает стандартные `first_open`, `session_start`, `user_engagement` и сведения о версии приложения, ОС и устройстве. Игра и редактор работают без сети; доставка аналитики выполняется SDK отдельно.

## Какие решения можно принимать

| Вопрос | Что смотреть | Возможное следующее действие |
| --- | --- | --- |
| Понимают ли новички, как начать? | `first_open → screen_view(journey) → level_start → level_move → first_parking` | Упростить первый экран или объяснение управления на конкретном выпадающем шаге |
| Какие уровни слишком трудны? | По типу/номеру: доля успешных попыток, рестарты/выходы, время, касания, откаты, звёзды | Исправить геометрию, порядок сложности или объяснение конкретного уровня |
| Где игроки застревают и уходят? | `driving_incident`, следующий откат/рестарт/выход, `level_end` и `level_interrupted` | Объяснить проблемный манёвр, улучшить восстановление после ошибки |
| Полезна ли помощь? | Подсказки, демонстрации, медленный режим; `hints_used`, `demo_used`, `hint_opens` и результаты | Сделать помощь заметнее в трудных местах или переработать её содержание |
| Что происходит после победы? | Экран результата → продолжение / повтор / шаринг / выход | Улучшить переход к следующему упражнению и желание улучшать результат |
| Работает ли личная практика? | Редактор → поиск пути/ручная практика → сохранение → повторная практика | Упростить редактирование, улучшить поиск пути или доступ к сохранённым |
| Помогает ли обмен парковками? | Открытие шаринга, копирование, валидный предпросмотр импорта, добавление, практика | Улучшить обнаружение шаринга или устранить ошибки импорта |
| Возвращаются ли люди? | Retention D1/D7/D30, активные дни, сессии, вовлечённое время; сегменты по первому успеху и функциям | Выбрать гипотезу, затем сравнить новую версию с предыдущей на сопоставимых группах |

Сравнивай одинаковые уровни, версии, платформы и стадию обучения. Более низкий успех у пользователей подсказок сам по себе не доказывает, что подсказки вредны: ими чаще пользуются в сложных ситуациях. Событие первой победы не повторяется после обычного сброса прогресса. Для пользователей, уже занимавшихся до подключения аналитики, оно не создаётся задним числом.

## События

| Событие | Когда / параметры |
| --- | --- |
| `analytics_ready` | Первый запуск аналитики в процессе; `player_cohort`: `new` / `existing` |
| `screen_view` | Реальный переход между экранами и диалогами; `screen_name`, `screen_class=ParkingCoach`. Перерисовки не создают просмотры |
| `navigation` | Нажатие нижней навигации; `destination` |
| `level_start` | Открытие попытки или повтор после рестарта; контекст уровня и попытки |
| `level_move` | Первое управление движением в попытке; позволяет отделить открытие от начала манёвра |
| `level_end` | `outcome=completed/restart/exit/demonstration`, строковый `success=true/false`, полная сводка попытки |
| `level_pause`, `level_resume` | Уход приложения в фон и возврат в незавершённую попытку |
| `level_interrupted` | При следующем запуске обнаружен незакрытый checkpoint; `outcome=process_restart` |
| `driving_incident` | Касание или край площадки; `incident=car/obstacle/boundary` и сводка состояния |
| `driving_action` | `action`: открытие подсказок, guidance on/off, precision on/off, rewind, demo start/play/pause/seek/complete, map gesture/zoom/fit, steer |
| `first_parking` | Первая успешная парковка нового локального прогресса; `level_type` |
| `chapter_complete`, `city_browse` | Пройденный или просмотренный квартал; `chapter` от 1 |
| `feature_use` | `feature` + `action`: продолжение/повтор результата, редактор из маршрута, сохранённые, базовые уроки, checkpoint, выход/редактирование из движения, сброс прогресса |
| `editor_action` | Первое использование вида изменения за посещение редактора: перемещение, загрузка, размеры, поворот, добавление/удаление препятствия; также запрос пути и ручная практика |
| `editor_template` | Выбор шаблона; `template=0/1/2` |
| `editor_exit` | Длительность посещения и число видов изменений: `elapsed_ms`, `edit_kinds` |
| `planner_start`, `planner_result` | Поиск пути: количество препятствий, длительность; `status=found/not_found/cancelled/error` |
| `saved_parking` | `action=create/update/copy/delete/edit/practice`, размер коллекции; при сохранении — число препятствий |
| `share_requested`, `share`, `share_error` | `content_type=result_image/parking_link`. Для `share`: `method=system/clipboard`, `status=sheet_opened/copied` |
| `parking_import_preview` | По одному событию каждого состояния за диалог; `status=empty/valid/invalid/unsupported`, `entry_point=manual/app_link` |
| `parking_import` | Подтверждённое добавление или открытие уже сохранённого варианта: `action=added/existing` |
| `app_language` (user property) | Язык интерфейса из системной конфигурации; поддерживаются все 12 локалей, иначе `en`. Событие ручного выбора языка больше не создаётся |

Названия действий в payload используют snake_case: например, `hints_open`, `guidance_on`, `demo_complete`, `map_gesture`, `move_object`. Сырые нажатия педалей, каждый кадр и изменения угла руля не отправляются. Первое взаимодействие с рулём и жестами карты учитывается один раз на попытку.

## Контекст и числовые показатели

Контекст: `level_type=campaign/basic/daily/custom`, стабильный `level_name` (`route_1`, `basic_1`, `daily`, `custom`), `level_number` и `chapter` от 1 для кампании, `has_reference`, `saved_layout`. Даты ежедневных упражнений и ID личных парковок не передаются. `entry_point` показывает, откуда открыли упражнение: `journey`, `daily`, `progress`, `practice`, `editor`, `next`, `launch` или `unknown` для тестовых/отдельных вызовов.

`attempt_id` — случайный идентификатор одной попытки, общий для её начала, движения, инцидентов и завершения/checkpoint. Он не идентифицирует человека. Используется для соединения событий в BigQuery; **не регистрируй его как custom dimension**. `attempt` — порядковый номер попытки внутри одного открытого экрана движения; после нового открытия экрана начинается с 1.

Сводка: `stars`, `contacts`, `boundary_count`, `rewinds`, `direction_changes`, `distance_cm`, `elapsed_ms`, `drive_ms`, `hints_used`, `slow_used`, `demo_used`, `hint_opens`, `step`. Везде отправляются целые числа; флаги — 0/1. `elapsed_ms` исключает фон, но включает размышление и чтение подсказок. `drive_ms` суммирует время управления движением в модели. `distance_cm` и смены направления отражают текущую попытку с учётом откатов, а число откатов и затраченное время не уменьшаются. `step` — индекс текущего этапа сопровождения, а не определение ошибки на произвольной траектории. Демо не выдаётся за успешный уровень; просмотр демо отмечается и в последующих попытках этого экрана.

Checkpoint сохраняется при начале и уходе в фон. ОС не гарантирует callback перед уничтожением процесса; поэтому `level_interrupted` может содержать неполные показатели и не означает доказанный отказ пользователя. Незавершённая попытка пользователя, который больше не открыл приложение, определяется по отсутствию закрытия в воронке. Не сравнивай только завершённые попытки, игнорируя такие старты.

Каждое событие содержит `schema_version=1`. User properties: `app_language`, `progress_stage` (`new/first_block/blocks_2_3/established`), `build_type` (`debug/release`), `player_cohort` (`new/existing`, определяется по наличию прежних локальных данных при первом подключении аналитики и сохраняется). Отделяй `existing` от чистых новых установок: автоматический `first_open` после добавления SDK сам по себе не доказывает, что человек впервые увидел приложение.

## Где смотреть и что настроить в консоли

1. Открой [Firebase-проект](https://console.firebase.google.com/project/parking-assistant-e39c1/analytics) → Analytics. Если аналитика ещё не включена, свяжи проект с Google Analytics через Project settings → Integrations. Переданные клиентские конфиги не предоставляют административного доступа к консоли.
2. В Google Analytics → Admin → Custom definitions создай event-scoped dimensions: `level_type`, `level_number`, `chapter`, `entry_point`, `outcome`, `action`, `feature`, `status`, `incident`, `content_type`, `method`, `stars`, `hints_used`, `demo_used`, `saved_layout`. Дополнительно можно `slow_used`, `has_reference`. Для свойств пользователя зарегистрируй `app_language`, `progress_stage`, `build_type`, `player_cohort`.
3. Создай custom metrics: `elapsed_ms` и `drive_ms` (Milliseconds), `contacts`, `boundary_count`, `rewinds`, `direction_changes`, `distance_cm`, `hint_opens`, `obstacle_count`, `library_count` (Standard). Размеры/метрики начинают работать после создания; для полного сырого анализа пригоден экспорт BigQuery.
4. В Reports смотри Retention и Engagement → Events / Pages and screens. В Explore создай Funnel exploration для первого открытия → начала уровня → начала движения → победы; фильтруй `level_end` по `outcome=completed`. В Free form сравни уровни по успехам, времени, касаниям и выходам. В Path exploration начинай с `level_result` или `driving_incident`, чтобы увидеть следующие действия.
5. Создай сегменты пользователей с `first_parking`, применявших подсказки/демо, сохранявших парковки и возвращавшихся в практику. Сопоставляй их D1/D7 с учётом уровня и версии. Не называй корреляцию доказанным эффектом функции.
6. Для подробных соединений включи BigQuery export в Project settings → Integrations по выбранным тобой условиям проекта. Готовые запросы — [analytics-queries.sql](analytics-queries.sql): сложность уровней, D1/D7 новых установок, принятие функций. Замени только путь к своему dataset. Настройки консоли, хранение и экспорт не изменяются автоматически из клиентского приложения.

## Конфиденциальность и управление

Сбор включён по умолчанию, выключается в настройках и сохраняет выбор после перезапуска на обеих платформах. Общий код блокирует новые события и user properties, нативный SDK также получает `setAnalyticsCollectionEnabled(false)`. Если включить сбор обратно во время попытки, сводка старой попытки не отправится: новая измеряемая попытка начнётся после повтора/открытия уровня. Старый checkpoint при выключении удаляется.

Названия и геометрия парковок, координаты поездки, размеры машины, ссылки, буфер обмена, тексты пользователя и контакты не попадают в продуктовые payload. Firebase использует собственные псевдонимные идентификаторы установки и сведения об устройстве; это не запись экрана и не полностью анонимные данные. Рекламный ID и AdServices permissions удалены на Android; iOS подключает `FirebaseAnalyticsCore` без рекламной identity-библиотеки, IDFV отключён. Рекламные consent-категории запрещены. Собственный `user_id` не задаётся.

Обновлён источник политики [privacy-policy.html](../store/privacy-policy.html). Перед публикацией приложения нужно разместить эту версию по публичному адресу политики и обновить декларации Data safety / App Store privacy. Клиентские Firebase-конфиги включены в проект; серверных сервисных ключей здесь нет.

## Проверка и поддержка версий

Android использует BoM 34.19.0 (Analytics 23.2.0), сохраняя Android 6 / API 23. BoM 35 требует API 24. Apple SDK закреплён на 12.11.0 для установленного Xcode 26.1.1; начиная с 12.12 требуется Xcode 26.2. Минимальный iOS остаётся 15.3. Bundle ID iOS приведён к `dev.icerock.parking.assistant` из предоставленного конфига. [Android releases](https://firebase.google.com/support/release-notes/android), [Apple releases](https://firebase.google.com/support/release-notes/ios).

Модульные тесты проверяют реальные успешные манёвры, однократное закрытие попытки, рестарт, демо, исключение фона, выключение сбора, нормализацию пользовательских уровней, checkpoints и устойчивость к недоступному SDK. `AnalyticsDeviceTest` проходит реальные UI-действия, переключатель и сохранение настройки, сохранение/копирование ссылки и шаринг результата; tee-адаптер одновременно проверяет payload и передаёт его в настоящий Firebase SDK. Изменённые настройки проверяются также при больших шрифтах на эмуляторе.

Для DebugView на Android:

```sh
adb -s DEVICE shell setprop debug.firebase.analytics.app dev.icerock.parking.assistant
adb -s DEVICE shell setprop log.tag.FA VERBOSE
# открыть приложение и выполнить действия
adb -s DEVICE logcat -d -s FA FA-SVC
# отключить debug-режим после проверки
adb -s DEVICE shell setprop debug.firebase.analytics.app .none.
```

На iOS запускай с `-FIRDebugEnabled -FIRAnalyticsDebugEnabled`; выключение — `-FIRDebugDisabled -noFIRAnalyticsDebugEnabled`. Debug-события не включаются в обычные отчёты и ежедневный BigQuery export. Для обычных данных задержка отчётности отличается от DebugView; новые custom definitions не появляются задним числом. [DebugView](https://firebase.google.com/docs/analytics/debugview), [screen views](https://firebase.google.com/docs/analytics/screenviews), [collection controls](https://firebase.google.com/docs/analytics/configure-data-collection).

Проверки можно воспроизвести после установки debug APK и test APK командой `python3 scripts/check_analytics.py`. [analytics-checks.json](analytics-checks.json) фиксирует результат UI-сценария, успешный HTTP 204 и шесть конфигураций настроек. Сырые SDK-логи остаются в игнорируемой `.local/`, поскольку содержат технические идентификаторы установки.
