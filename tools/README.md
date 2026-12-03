# Ассеты и визуал

Исходные SVG из Figma Community: **Pixel Cards** by Andrey B., CC BY 4.0.
https://www.figma.com/community/file/1338567317484708249/pixel-cards

Шрифт: **Medeo Pixel by DNF**, OFL 1.1. Лицензия лежит в
`app/src/main/res/raw/ofl_medeo_pixel.txt`, сам шрифт — в
`app/src/main/res/font/medeo_pixel_square.ttf`.

## Структура `tools/`

- `figma_svg_v2/` — SVG-карты (51 штука, без белого фона). Дама червей собрана отдельно, см. ниже.
- `foundation_svg/` — 4 масти для пустых foundation-слотов.
- `rubashka.svg` — рубашка карт, пиксельный узор.
- `koloda.svg` — изображение колоды (stock).
- `pixel_solitaire_dark_green_bg.svg` — фон экранов.
- `pixel_solitaire_app_icon_pixel.svg` — иконка приложения.
- `buttons_icons_centered/` — актуальные SVG кнопок и иконок.
- `Pixel_Cards_Community_v2.zip`, `Pixel_Cards_Community_v3.zip`,
  `Pixel_Solitaire_Buttons_Icons_Centered.zip` — исходные архивы.
- `svg_to_vectordrawable.py` — конвертер SVG → VectorDrawable (понимает opacity вида `.48`).
- `expand_svg_patterns.py` — разворачивает `<pattern>`/`<use>` в явные фигуры.
- `svg_text_to_paths.py` — переводит `<text>` SVG в контуры шрифта (для надписей кнопок).
- `make_button_frames.py` — собирает готовые drawable кнопок и иконок из архива.

## Конвертация

```bash
python svg_to_vectordrawable.py --dir figma_svg_v2 --out-dir ../app/src/main/res/drawable --prefix card_ --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py rubashka.svg ../app/src/main/res/drawable/card_back_pixel.xml --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py koloda.svg ../app/src/main/res/drawable/deck_pixel.xml --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py foundation_svg/S.svg ../app/src/main/res/drawable/foundation_spades.xml --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py foundation_svg/H.svg ../app/src/main/res/drawable/foundation_hearts.xml --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py foundation_svg/D.svg ../app/src/main/res/drawable/foundation_diamonds.xml --width-dp 42 --height-dp 58
python svg_to_vectordrawable.py foundation_svg/C.svg ../app/src/main/res/drawable/foundation_clubs.xml --width-dp 42 --height-dp 58
python expand_svg_patterns.py pixel_solitaire_dark_green_bg.svg bg_expanded.svg
python svg_to_vectordrawable.py bg_expanded.svg ../app/src/main/res/drawable/bg_pixel_dark.xml
python svg_to_vectordrawable.py pixel_solitaire_app_icon_pixel.svg ../app/src/main/res/drawable/ic_launcher_foreground.xml --width-dp 108 --height-dp 108
python make_button_frames.py
```

Первая команда не перезаписывает `card_qh.xml`: старый `figma_svg_v2/QH.svg` удалён,
дама червей собирается вручную как `layer-list` из `QD.svg` и `QH.jpg`.

`expand_svg_patterns.py` нужен, потому что VectorDrawable не поддерживает `<pattern>` и
`<use>`: шашечки, крапинки и масти фона превращаются в обычные `path` внутри `group`.
`svg_text_to_paths.py` переводит надписи и иконки кнопок в контуры — иначе `<text>`
из SVG пропал бы при конвертации.

## Как подключено

- Карты лежат в `res/drawable/card_*`, `PixelUi` сам находит ресурс по достоинству
  и масти (`card_as`, `card_10h`, …); рубашка — `card_back_pixel`. Дама червей
  собрана как `layer-list`: векторная рамка `card_qh_frame.xml` из `tools/QD.svg`
  и JPEG-арт `card_qh_art.jpg` во внутренней области карты. Bitmap задан явным
  размером 34.59×48.72 dp (прямоугольник `x=6 y=8 width=56 height=79` SVG в
  масштабе 42×58 dp) и отцентрирован — иначе `layer-list` унаследовал бы
  intrinsic size 847×1200 px от JPEG и картинка перекрыла рамку. Отдельного
  масштаба в `PixelUi` нет. Скрипт — `tools/convert_qh_card.py`.
- SVG-арт показывается без программной подложки: рамка и фон уже нарисованы в SVG.
  Единственная программная обводка — золотая рамка у выбранной карты.
  Никакие элементы SVG, включая линии `#DCE2F0`, не удаляются.
- Колода — `deck_pixel`; пустая колода — зелёный слот с золотой рамкой и иконкой
  `reset_icon`. Пустые foundation — `foundation_spades` и т.д., пустые столбцы —
  контур в цвете `gold_dim`.
- Размеры карт и перекрытие столбцов заданы в `res/values/dimens.xml` (42×58 dp,
  открытые 35 dp, рубашки 36 dp, минимальный видимый уголок 23 dp).
- Цвета — в `res/values/colors.xml`, стили экранов, текста и кнопок — в
  `res/values/styles.xml`, эффект нажатия кнопок — в `res/animator/button_press.xml`.
- Иконка приложения: `drawable/ic_launcher.xml` и `drawable/ic_launcher_round.xml`
  (векторный fallback), `drawable/ic_launcher_foreground.xml` +
  `drawable/ic_launcher_background.xml`; adaptive-icon для API 26+ лежит в
  `drawable-anydpi-v26`. Манифест ссылается на `@drawable/ic_launcher` и
  `@drawable/ic_launcher_round`: в `mipmap` не осталось XML, так как lint
  требует, чтобы теги `<vector>` и `<layer-list>` лежали в `drawable`.
  Масштаб `0.65` применён ко всем векторным вариантам, чтобы карты оставались
  внутри safe zone.
- Аватар на экране «Об авторе»: исходный `tools/author_avatar.svg` содержит
  встроенный PNG, поэтому изображение извлечено в
  `res/drawable-nodpi/author_avatar.png` (232×232) и используется напрямую без
  рамки. Скрипт — `tools/extract_author_avatar.py`.
- Фон всех экранов — `bg_pixel_dark`. Кнопки и иконки используют `btn_*_frame`,
  `icon_home_frame`, `icon_undo_frame`; новые SVG иконок лежат в `tools/` и
  сконвертированы в `res/drawable/icon_*_frame.xml` скриптом
  `tools/convert_button_icons.py`. Из-за темы Material3 у кнопок снимается
  `backgroundTint`, иначе рама окрашивается в фиолетовый.

## Ограничения

VectorDrawable не поддерживает текст, фильтры, маски и clipPath. Экспортируй из Figma
только геометрию (в наборе это `rect` и простые `path`).
