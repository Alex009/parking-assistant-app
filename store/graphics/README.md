# Иконка Parking Coach

Крупный **P** обозначает парковку; машина показана спереди, знакомым силуэтом с лобовым стеклом, фарами и колёсами. Три контрастных цвета из приложения, простые залитые формы. Детали траектории и разметки оставлены для обучающих экранов.

[Превью, включая настоящие 64/48/32 px](icon-preview.png) · [Круг, скруглённая маска, тематическая версия](icon-masks.png) · [Проверки](icon-validation.json)

- `scripts/render_icon.py` — единый источник геометрии; `icon.svg` — векторный экспорт 1024×1024.
- `icon-512.png` — Google Play, 24-bit RGB PNG без прозрачности.
- `../../iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png` — iOS 1024×1024; магазинная копия — `../app-store/icon-1024.png`.
- Android: отдельные legacy, adaptive foreground и monochrome. Общая геометрия берётся из одного источника `scripts/render_icon.py`. Монохромный знак сохраняет отверстия в P, лобовом стекле и фарах.

Файлы для магазинов квадратные, без заранее нарисованной внешней маски. Маски и тематические цвета применяет система. Растризация выполняется через librsvg: это сохраняет все фигуры SVG, включая заполнения и отверстия. Генератор не запускает эмуляторы; ImageMagick ограничен двумя потоками.

```sh
python3 scripts/render_icon.py
python3 scripts/check_icon.py
python3 scripts/check_store.py --report .local/icon-store-checks.json
python3 scripts/package_store.py --icons-only
```

Нужны Python 3, ImageMagick 7 и `rsvg-convert` (librsvg). Последняя команда заменяет иконки в уже подготовленном архиве, сохраняя остальные релизные материалы. Для полной пересборки комплекта используется обычный `scripts/package_store.py`.

Проверены: одинаковая геометрия Android/iOS/магазинов, размеры и отсутствие альфа-канала в PNG, минимальный размер знака 48 dp, центральная безопасная зона 66×66 dp, вписывание в круг диаметром 66 dp и отдельная монохромная версия. Превью 32/48/64 px оцениваются без увеличения; программная проверка не заменяет оценку узнаваемости людьми.

Рекомендации, изученные 2 декабря 2026 года:

- [Apple Human Interface Guidelines — App icons](https://developer.apple.com/design/human-interface-guidelines/app-icons/): простой узнаваемый образ, заполненные формы, минимум мелких деталей, единый знак на разных платформах.
- [Android — Adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive): отдельные слои, знак 48–66 dp, безопасная зона и монохромный слой.
- [Google Play — Store listing best practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en): масштабируемость, важное содержимое ближе к центру, согласованная палитра и минимум текста.
