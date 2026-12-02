# Материалы магазинов — Parking Coach 0.4.0 (7)

Русский и английский комплекты. Четыре карточки в порядке загрузки:

1. **Траектории** — куда пойдут углы кузова при движении назад.
2. **Обучение по шагам** — когда менять положение руля.
3. **Откат ошибки** — место касания и возможность попробовать иначе.
4. **Своя ситуация** — репетиция знакомого парковочного места.

[Google Play: превью](preview.jpg) · [App Store: iPhone](app-store/preview-iphone.jpg) · [App Store: iPad](app-store/preview-ipad.jpg)

| Куда загружать | Файлы |
| --- | --- |
| Google Play: название, краткое/полное описание, изменения | `listings/{ru-RU,en-US}/*.txt` |
| Google Play: четыре скриншота 1080×1920 | `listings/{locale}/images/phoneScreenshots/` |
| Google Play: баннер 1024×500 и иконка 512×512 | `listings/{locale}/images/{featureGraphic,icon}.png` |
| App Store: название, подзаголовок, описание, промотекст, ключевые слова, изменения | `app-store/{ru-RU,en-US}/*.txt` |
| App Store: четыре скриншота iPhone 1320×2868 | `app-store/{locale}/screenshots/iphone-6.9/` |
| App Store: четыре скриншота iPhone 1206×2622 | `app-store/{locale}/screenshots/iphone-6.3/` |
| App Store: четыре скриншота iPad 13″ 2064×2752 | `app-store/{locale}/screenshots/ipad-13/` |
| App Store: иконка 1024×1024 для сверки с иконкой сборки | `app-store/icon-1024.png` |
| Заметки ревьюеру и оставшиеся поля публикации | [submission-notes.md](submission-notes.md) |
| Страницы для размещения на своём HTTPS-хостинге | `privacy-policy.html`, `support.html` |

Загружай отдельные PNG по номерам 01–04. Превью предназначены для просмотра. Старые MP4 и галерея города не входят в новый комплект: этот релизный пакет подготовлен без видео.

## Что изображено

Это захваты работающего приложения: Android 1080×2400, iPhone 17 Pro Max и iPad Pro 13″. Первые три кадра сняты в обычной тренировке, с настоящими рулём и педалями. На втором Android-кадре видны парковка и подсказка точки поворота без открытых меню или диалогов; на iOS открыта штатная подсказка. Ползунка демонстрации нет. На четвёртом — настоящий редактор своей ситуации.

Вёрстка сохраняет пропорции захватов: интерфейс не растянут. Заголовки занимают верхние 16,5% карточки. Нет вымышленных траекторий, дорисованного интерфейса, наград или обещаний результата в реальном вождении. Иконка — крупный P и машина спереди; она едина для приложения и магазинов. [Дизайн, малые размеры и маски](graphics/README.md). `asset-manifest.json` содержит порядок, размеры, описания и SHA-256 исходных кадров; сами кадры находятся в `sources/0.4.0/`.

Фичеграфика — выбранная композиция **«Парковка по шагам.» / “Parking step by step.”** из векторной графики приложения. Сохранены палитра, форма машин и геометрия параллельного манёвра; вся сцена повёрнута для горизонтального баннера. Это отдельная иллюстрация, без скриншота интерфейса и без нейрогенерации. [Исходники, варианты, маленькие превью и проверка рекомендаций](graphics/feature-native/README.md). Для обновления только фичеграфики: `python3 scripts/render_feature_graphics.py --publish-selected`.

## Проверка и сборка пакета

Команды выполняются из корня репозитория; для загрузки готовых файлов запускать их не нужно.

```sh
python3 scripts/render_store.py
python3 scripts/check_store.py
python3 scripts/package_store.py
```

Архив: `release/parking-coach-0.4.0-store-assets.zip`. Никаких сборок приложения или ключей в нём нет.

Для пересъёмки Android нужен отдельный тестовый эмулятор с актуальной debug-сборкой. Сценарий **очищает только данные приложения на этом эмуляторе**, отключает аналитику, выставляет 1080×2400 и стандартный размер текста:

```sh
python3 scripts/capture_store_android.py --serial emulator-5554
```

Для пересъёмки только второго русского кадра добавь `--locale ru-RU --panel 02-steps`. Остальные исходные PNG сохранятся; данные приложения на тестовом эмуляторе также будут очищены.

iOS: запусти только `ParkingCoachUITests/testStoreLearningScreenshots` через `TEST_RUNNER_STORE_CAPTURE=1 scripts/test-ios.sh SIMULATOR_UUID -jobs 2 -only-testing:iosAppUITests/ParkingCoachUITests/testStoreLearningScreenshots`, затем экспортируй именные вложения скриптом `scripts/import_store_ios.py RESULT.xcresult iphone` (или `ipad`). Используй светлую тему, размер текста `large`, портрет и строку состояния 9:41. Устройство iPad должно быть 13″. Тестовые запуски сбрасывают только данные тестируемого приложения и отключают аналитику.

Сценарии съёмки выключены в обычном прогоне тестов и включаются только переменной `TEST_RUNNER_STORE_CAPTURE=1`. Снимай устройства по очереди и выключай каждое после съёмки. Для восстановления прерванного запуска есть отдельные сценарии `testStoreRussianPhoneScreenshots` и `testStoreRemainingTabletScreenshots`; `import_store_ios.py --allow-partial` добавляет завершённые кадры к уже сохранённым. Не нужно переснимать готовые устройства и локализации.

Для рендера нужны Python 3, ImageMagick 7 и `rsvg-convert` (librsvg). На других ОС задай `STORE_FONT` и `STORE_FONT_BOLD` с поддержкой кириллицы; SVG-фичеграфика использует Arial с системным `sans-serif` fallback.

## Проверенные требования

Проверено 1 декабря 2026 года. Для Google Play выбран 9:16 и четыре изображения от 1080×1920 — формат, рекомендованный для расширенных показов приложения. Для App Store подготовлены отдельные семейства iPhone и iPad, PNG без альфа-канала. Разрешения захвата устройства и готовой маркетинговой карточки различаются; пропорции самого интерфейса сохраняются.

Источники: [Google Play: изображения](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en), [Google Play: поля описания](https://support.google.com/googleplay/android-developer/answer/9859152), [Apple: размеры](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications), [Apple: оформление страницы](https://developer.apple.com/app-store/product-page/), [Apple: поля версии](https://developer.apple.com/help/app-store-connect/reference/app-information/platform-version-information).
