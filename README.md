# TUXlarped

Чёрно-белый лаунчер, который запускает **только Hatred** на Android (Wine + Box64 + DXVK/Turnip на базе движка Winlator).
Кнопки: **PLAY** и **SELECT GAME**. Внизу подпись *Launcher by User*.

## Как это устроено

В репозитории лежит только ваш код. Движок (Wine/Box64/XServer) workflow скачивает при сборке
с `brunodev85/winlator-app` на зафиксированном коммите (`engine.lock`), накладывает `overlay/`
и ваши компоненты из `components/*.7z`, затем собирает APK.

    overlay/        код и ресурсы TUXlarped (LauncherActivity, выбор игры, сенсорное управление)
    scripts/        assemble.py: накладывает overlay, патчит 3 места в XServerDisplayActivity, распаковывает компоненты
    components/     ваши box64/dxvk/vkd3d/wined3d/turnip .7z
    engine.lock     откуда и какой коммит движка брать
    .github/workflows/build-apk.yml   автосборка APK в Actions

## Сборка

Любой push в `main` запускает Actions. Готовый файл: **Actions -> последний запуск -> Artifacts -> TUXlarped-apk**.
Тег `v0.1` (и любой `v*`) дополнительно создаёт Release с APK.

## Управление

* При запуске игры: сенсорная мышь (тап = клик) и кнопка SKIP для заставок (первые 90 с).
* Маленькая иконка вверху по центру переключает режим: касание-мышь / ПЕШКОМ / МАШИНА / РОЛИК.
* ПЕШКОМ: левый стик - ходьба (WASD), правый стик - прицел (курсор вокруг персонажа, автоогонь),
  кнопки: огонь, прицел (ПКМ), перезарядка (R), добивание (Q), действие/сесть (E),
  смена оружия (1/2/3), смена гранат (4), бросок гранаты (G), кувырок (Space), спринт (Shift), присесть (Ctrl), пауза (Esc).
* МАШИНА: руль влево/вправо, газ (W), тормоз/задний (S), ручник (Space), выйти (E).
* Кнопка Back / жест 4 пальцами - меню паузы (RESUME / KEYBOARD / EXIT GAME).

Раскладка клавиш взята из гайда по Hatred, проверьте её в игре (Options -> Controls) и при необходимости
поправьте в `TuxControlsView.java`. Остальные настройки (разрешение, версии DXVK/Box64/Turnip, автоогонь) - в `TuxConfig.java`.

## Важно

* Идентификатор приложения - `id.tuxlarped` (не `com.winlator`), поэтому TUXlarped ставится рядом с обычным Winlator.
  Старый путь, зашитый в rootfs/Box64/драйверах, заменяется при сборке (`scripts/patch_paths.py`); длина id специально такая же (12 символов).
* Игру нужно скопировать на телефон самому. Select Game ищет `Hatred.exe` или `Hatred-Win64-Shipping.exe`.
* Слово Winlator вычищено из уведомлений, папок и строк; интерфейса Winlator в приложении нет.
* Движок - LGPL-2.1 (Winlator). Код TUXlarped в `overlay/` - ваш.
