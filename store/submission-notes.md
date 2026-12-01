# Перед отправкой 0.4.0 (7)

Тексты и графика готовы для двух локализаций: `ru-RU` и `en-US`. Загружай ровно четыре скриншота из соответствующей папки, в порядке 01–04. На App Store не загружай Android-кадры и Play-баннер. Поле What’s New нужно только при обновлении существующей версии.

Остаются данные владельца аккаунта и размещение страниц:

- Публичные HTTPS URL политики конфиденциальности и поддержки. Исходники: `privacy-policy.html` и `support.html`. URL в проекте не задан, вымышленного адреса в текстах нет.
- Copyright и юридические сведения издателя, контакт ревьюера в App Store Connect. Адрес поддержки из проекта: `parking-assistant@icerock.dev`.
- Разделы Data safety и App privacy должны учитывать Firebase Analytics, включённый по умолчанию с отключением в настройках. Не указывай «данные не собираются». Фактические события и настройки SDK: `docs/analytics.md`; актуальный текст политики приложен.
- Подписанные магазинные сборки и проверка доступности номера 7 / версии 0.4.0 в аккаунтах. Материалы сами по себе не подтверждают готовность подписей. Инструкции: `docs/release.md`, `docs/ios.md`.

Черновая категория по основному назначению: Education / Образование. Возрастной рейтинг заполняется по анкете магазина, а не по изображению автомобиля.

## App Review notes — paste in English

Parking Coach is a low-speed parking education simulator. All functionality is available without an account, login, subscription or purchase.

Open the Learn tab and choose a lesson. Rotate the steering wheel, select R or D and hold GO to move; release GO to stop. Corner trajectories show the predicted turning space. The information button opens step hints. Guided practice stops at steering changes. If you make contact, the screen identifies the contact point and offers Rewind. The driving menu also provides a maneuver demonstration and independent practice without hints.

The My parking tab opens the manual layout editor. Users can position cars, the parking space and obstacles and practice their own approximate situation. The app does not locate or reserve parking spaces, control a real vehicle or use device location. Lessons and the editor work offline. Optional Firebase usage analytics can be disabled in Settings.

No review credentials are required. Support: parking-assistant@icerock.dev.
