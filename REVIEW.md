# Ревью Style Aura (Minecraft 1.21.4, Yarn 1.21.4+build.8, Fabric API 0.119.4, Java 21)

Проверены целиком все файлы `src/`: `StyleAuraClient`, `AuraConfig`, `ConfigManager`,
`AimController`, `KillAuraEngine`, `ModuleState`, `TargetSelector`, `BasicPanelScreen`,
`HotkeyPoller`, `fabric.mod.json`, оба lang-файла, `build.gradle`/`gradle.properties`/`settings.gradle`.

Отсутствующие данные: в репозитории и в загруженном файле нет `build.log` по ТЗ
(файл заканчивается на «Непроверенное API»), есть только «Часть 1/3». Ошибки из ТЗ
восстановлены по самому коду из .txt и сверены с Yarn 1.21.4.

## Ошибки в коде из ТЗ (.txt) — в проект НЕ вносились, ядро в репозитории лучше

1. `core/AimController.java`, `core/KillAuraEngine.java` → 1-я строка файла:
   перед `package` стоит мусор из чата `[25.12.2026 20:22] Unchain — ...:`. Файл целиком с таким заголовком не компилируется.
2. `KillAuraEngine.java` → `ModuleState.setEnabled(false)` и `ModuleState.enabled()`:
   таких методов нет, есть публичное поле `ModuleState.enabled`. Компиляция падает.
3. `KillAuraEngine.java` → `c.world.getEntityById(lastTargetUuid.hashCode())`:
   `UUID.hashCode()` не равен entity id игрока. Проверка «цель умерла после килла»
   почти никогда не сработает (возможны и случайные совпадения). В репозитории верно:
   хранится прямая ссылка на сущность (`lastAttackTargetRef`).
4. `KillAuraEngine.java` txt — инстанс-API (`new KillAuraEngine()`, `engine.tick(...)`),
   `AimController.AIM_TOLERANCE_DEG`, `computeAim(c, target)`, `TargetSelector.getTarget()/getName()`:
   несовместимо с существующими вызовами в `StyleAuraClient` (`KillAuraEngine.tick(client)`),
   `TargetSelector.currentTarget()/name()/distance()`, `AimController.computeAim(target)/applyInstant()/aimToleranceDeg`.
   Замена файлов «как есть» ломает весь проект. Статический вариант в репозитории —
   тот же «один экземпляр» движка (singleton-состояние, приватный конструктор), оставлен без изменений API.
5. `TargetSelector.java` txt → `dir()`: `center(me).subtract(center(t))` — вектор инвертирован
   (от цели к себе). Приоритет FOV считал угол ~180°−истинный и выбирал игрока за спиной.
6. `TargetSelector.java` txt → FOV: `if (key > 180.0) key = 999.0;` — мёртвый код: `acos` даёт угол только в [0°, 180°].
7. `TargetSelector.java` txt: удержание цели без проверки `isRemoved()`/смены мира —
   после респавна/смены измерения осталась бы «цель-призрак». В репозитории это закрыто `isValidTarget`: `isRemoved`, `getWorld() != player.getWorld()`, мёртв, спектатор, range.
8. `KillAuraEngine.java` txt: нет проверки `interactionManager == null`; `AimController.computeAim` txt
   дёргает `c.player` без null-check → NPE при дисконнекте/респавне.
9. `KillAuraEngine.java` txt: смерть своего игрока безусловно выключает модуль, игнорируя
   `cfg.disableOnDeathOrKill`; плюс мёртвый `if (lastTargetUuid.equals(c.player.getUuid())) { /* noop */ }`.
10. `KillAuraEngine.java` txt: неиспользуемые импорты `net.minecraft.block.Block`
    и `com.example.styleaura.core.ModuleState` (тот же пакет), `System.getLogger` вместо принятого в проекте SLF4J.

Итог по ядру из ТЗ: функционально в репозитории уже было реализовано всё из ТЗ
(приоритеты, 5 анти-условий, интервал/TPS-sync, профиль перезарядки, детект килла),
поэтому файлы ядра из .txt заменять не стал — исправил точечно (ниже). Панель и lang по ТЗ отсутствовали — реализованы.

## Исправлено в существующем коде

1. `core/TargetSelector.java` → `centerDistance()`: из dy вычитались ноги игрока
   (`player.getY()`), а цели — её центр. Дистанция на ровной поверхности завышалась
   ~на 0.9 блока, цели у границы `range` ошибочно отсекались. Теперь центр–центр.
2. `core/TargetSelector.java` → `tick()` (путь удержания цели): список кандидатов не очищался,
   держал ссылки на `PlayerEntity` прошлых тиков. Добавлен `CANDIDATES.clear()`.
3. `core/TargetSelector.java` → `nameOf()`: `getGameProfile().getName()` без null-защиты —
   у пустых/offline-профилей возможен null → NPE в тике. Теперь fallback на `getName().getString()`.
4. `core/TargetSelector.java` → ветка FOV не сохраняла `bestDist`, дистанция выбранной цели
   пересчитывалась. Теперь сохраняется в цикле, как в LOW_HP.
5. `core/KillAuraEngine.java` → порядок в `tickInternal()`: анти-условия проверялись ДО
   `TargetSelector.tick`, поэтому при еде/инвентаре/добыче состояние цели замораживалось
   (панель показывала устаревшую цель). Теперь сначала селектор, потом анти-условия (как в ТЗ).
6. `core/KillAuraEngine.java` → `tick()`: флаг `errorLogged` никогда не сбрасывался —
   после первой transient-ошибки все последующие ошибки молча подавлялись до перезапуска игры.
   Теперь сброс после успешного тика.
7. `core/KillAuraEngine.java` → интервал: при скачке системных часов назад
   `now - lastAttackMs` уходил в минус и аура «зависала» навсегда. Теперь отрицательное значение = интервал истёк.
8. `core/AimController.java` → `applyInstant()`: сохранённая наводка не потреблялась,
   повторный вызов заново телепортировал камеру по устаревшей цели. Теперь `hasAim=false` после применения.
9. `input/HotkeyPoller.java` → `onEndClientTick()`: `client.getWindow().getHandle()` без проверки —
   на ранних тиках окно может отсутствовать. Добавлен null-guard со сбросом prev-состояний.
10. `gui/BasicPanelScreen.java` — реализовано по ТЗ и отсутствовало: кнопка цикла приоритета
    (CLOSEST → LOW_HP → FOV), 5 переключателей условий (`onlyWithSword`, `dontHitWhileMining`,
    `dontHitInInventory`, `dontHitWhileEating`, `disableOnDeathOrKill`), строка текущей цели
    с дистанцией, всё через `markDirty()`/`flush()` (flush — в `close()`, как было).
    Тексты кэшируются (приоритет/условия/цель пересобираются только при изменении, дистанция — с точностью 0.1).
    Заодно исправлено перекрытие: подпись дальности раньше рисовалась поверх ряда кнопок `−0.5/+0.5`.
11. Lang-файлы: добавлены ключи `styleaura.priority.closest|lowhp|fov` (+`label`),
    `styleaura.condition.only_with_sword|dont_hit_while_mining|dont_hit_in_inventory|dont_hit_while_eating|disable_on_death_or_kill`,
    `styleaura.state.on|off`, `styleaura.target.none`, `styleaura.target.status` — в `en_us.json` и `ru_ru.json`.
12. `fabric.mod.json`: убраны шаблонные description/authors/contact на fabric-example-mod,
    указана реальная страница проекта; entrypoint `client` → `StyleAuraClient` на месте,
    `environment: "client"` — клиентские классы на dedicated server не грузятся, миксинов нет (и не нужны).
13. Дубликат проекта в `workspace/src` синхронизирован с корневым `src` (в т.ч. добавлен отсутствовавший `icon.png`).

## Сознательно не изменял (работает, менять API — риск)

- Статическая архитектура ядра (см. пункт 4 выше про ТЗ): один экземпляр состояния движка, вызовы из `StyleAuraClient` в порядке ТЗ: HotkeyPoller → Engine → ConfigManager.tick().
- `AimController.isAimedAt()` после `applyInstant()`: при instant-наводке угол ~0° по построению,
  проверка формальная. Это сохранённое поведение instant-aim; «чинить» обратным порядком = аура перестанет бить без ручной наводки.
- Дубли `lastAttackMs`/`lastAttackTimeMs` в `KillAuraEngine`: первое поле — публичный акцессор `lastAttackMs()` (профиль 1C), второе — окно детекта килла; оставлены синхронно.
- Панель не скроллится: при очень большом GUI-scale (маленькая высота) низ панели может уехать за экран. Лечится уменьшением GUI Scale; скролл — отдельная задача.

## Сборка jar

`gradlew build` (Loom) в песочнице невозможен: хосты `maven.fabricmc.net`, Mojang piston,
mavenCentral и `services.gradle.org` недоступны по сетевой политике окружения, JDK в образе нет.
Поэтому jar собран эквивалентным конвейером:

1. JDK 21 взят из PyPI-пакета `jdk4py` (JRE), компилятор — настоящий OpenJDK javac внутри
   TeaVM/WASM (`@wasm-oj/toolchain-java` + Node WASI/JS-runtime). Исходники компилировались
   против стабов API, сигнатуры которых сверены с официальными Yarn-маппинга 1.21.4;
   в копии для компиляции сняты только аннотации `@Override` (у них SOURCE-retention —
   в байткод не попадают, в репозитории аннотации на месте; TeaVM-javac на них падает с ICE).
2. Байткод перемаплен named → intermediary собственным ремаппером по Yarn mappings
   (классы, поля, методы, дескрипторы, сигнатуры, имена переопределяющих методов).
3. Валидация: все ссылки (owners/names/descriptors), все члены классов и все сигнатуры
   нового jar попарно сверены с предыдущим Loom-jar в `workspace/artifacts` — расхождений
   по старому коду нет, добавления — только новый код панели/селектора. Плюс smoke-тест
   на JRE 21: классы jar загружаются, верифицируются и исполняются.
4. Кэш `.gradle`/`build` после сборки удалён (в репозитории их нет), jar лежит в
   `workspace/artifacts/style-aura-1.0.0.jar` (+ `-sources.jar`).

Каноническим артефактом всё равно является `./gradlew build` на машине с сетью и JDK 21 —
исходники в `src/` к этому готовы, байткод обязан совпасть по ссылкам с собранным здесь jar.

## Осталось под вопросом

- Нет частей 2/3 ТЗ и `build.log` — если там были правки GUI/конфига/профилей, они не применены.
- Панель без скролла: при большом GUI Scale высота продолжит вылезать за экран (см. выше).

## Часть 1C (обучение стилю, профиль, HUD, статистика)

Новые файлы: `mixin/SwingRecordMixin.java`, `profile/StyleProfile.java`, `profile/ProfileManager.java`, `hud/AuraStats.java`, `hud/AuraHud.java`. Патчи: `AuraConfig`, `KillAuraEngine`, `StyleAuraClient`, `BasicPanelScreen`, `style-aura.mixins.json`, `fabric.mod.json`, lang en/ru.

Исправлено относительно ТЗ (иначе не компилировалось/не работало бы):
- `ModuleState.enabled()` в ТЗ не существует — везде поле `enabled`.
- `AuraHud`: не было переменной `engine`; использованы статичные `TargetSelector.currentTarget()/name()/distance()`.
- `ProfileManager`: мёртвая проверка первого удара (lastAttackMs присваивался до неё); сброс интервала при gap<40; пересборка по count%20 при полном буфере сортировала бы 3×400 на каждый удар — заменено на порог по приросту выборки. `tick` не затирает настройки молча: пишет только при изменении, раз в секунду; учитывает tpsSync. Конфликт с `KillAuraEngine.applyProfile` — эффекты складываются (max), задокументировано.
- `AuraHud` рамка: `getBoundingBox()` — мировые координаты, а javadoc `WorldRenderContext.consumers()` требует координаты вершин относительными камере — позиция камеры (`gameRenderer.getCamera().getPos()`) вычитается из рамки.
- `KillAuraEngine` патч ТЗ (setEnabled/selector) не существует; onKill перенесён из-под флага disableOnDeathOrKill — статистика киллов считается всегда.
- Миксин кладёт в массив `client` (иначе dedicated server упал бы на клиентском классе), mixins.json подключён в fabric.mod.json.
- Lang: переиспользованы существующие styleaura.state.on/off вместо дублирующих on/off из ТЗ.
- AuraStats.activeMs инкрементируется из тика движка.

Сборка: jar пересобран тем же конвейером (TeaVM javac + ремап в intermediary), 18 классов, smoke-тест на JRE 21 пройден (дефолты профиля, sanitize-гарды, статистика). Кэшей .gradle/build в репозитории нет.

## Ползунок дистанции (замена кнопок -0.5/+0.5)

Кнопки шага 0.5 заменены на ванильный `SliderWidget` (внутренний класс `RangeSlider`): значение 0..1 линейно отображается в диапазон 1.0–6.0 и квантуется к сетке 0.1 блока (2.8, 3.2, 6.0 и т.д.). Подпись ползунка — существующий ключ `styleaura.screen.range_value`, обновляется в `updateMessage()` и при программных изменениях конфига. Ключи `button.range.decrease/increase` удалены из lang. Jar пересобран встраиванием перекомпилированного `BasicPanelScreen` (+`$RangeSlider`) в существующий артефакт с ремапом в intermediary по yarn 1.21.4 (SliderWidget=class_357, applyValue=method_25344, updateMessage=method_25346, value=field_22753); все ссылки провалидированы.

## Liquid Glass HUD (жидкое стекло + гибкие настройки)

Новый пакет `render/`: `BackdropCapture` (копия главного framebuffer в SimpleFramebuffer glBlitFramebuffer-ом, пересоздание при resize, не более одного blit за кадр и только при видимой стеклянной панели), `GlassShader` (core-шейдер `style-aura:core/liquid_glass`: SDF-скругление с 1px AA, преломление к центру у краёв с t², poisson-размытие фона на 13 сэмплов, микс с тонировкой, блик по контуру ~1.5px ×1.6 сверху/×0.6 снизу; ключ регистрируется в `ShaderProgramKeys.getAll()`, программа — через `ShaderLoader.getOrCreateProgram` + `RenderSystem.setShader(ShaderProgram)`), `RoundedRectRenderer` (SIMPLE-fallback без шейдеров: fill-полосы по кэшу ширин строк радиуса 0..16, полупиксельное AA углов, блик верх/низ), `GlassRenderer` (выбор режима: AUTO/SHADER при отсутствии Iris и незалаченных ошибках, иначе SIMPLE; хедер и карточки строк поверх стекла в обоих режимах).

HUD (`AuraHud`): стеклянная панель 4,4 со скруглением, тёмный хедер с акцентным заголовком `styleaura.hud.title`, 4 тёмные карточки строк, текст `textColor`, акцент `accentColor`. При `glassEnabled=false` — прежний голый текст. Ванильный HUD и рамка цели не тронуты.

Настройки — поля `AuraConfig` (персистентно, клампы в `sanitize()`): `glassEnabled=true`, `glassMode=AUTO/SHADER/SIMPLE`, `glassTintColor=0xFF5B2FC9`, `glassOpacity=0.45`, `cornerRadius=8` (0–16), `distortionStrength=0.35`, `distortionEdgeWidth=10` (2–24), `blurRadius=4` (0–8), `borderHighlight=0.30`, `accentColor=0xFF5CE6A8`, `textColor=0xFFF0F0F5`, `headerColor=0xE61E1F22`, `rowColor=0xFF1E1F22`. В панели настроек добавлена строка кнопок «Жидкое стекло»/«Режим стекла» (нижние ряды сдвинуты на 20px). Ошибка шейдера/захвата фона = однократный лог и вечный SIMPLE до конца сессии, без краша; после отрисовки сбрасываются цвет шейдера и текстура слота 0.

Сборка: jar пересобран тем же конвейером (TeaVM javac + ремап в intermediary по yarn 1.21.4 + splice): 34 entries, +4 класса render, +`AuraConfig$GlassMode`, +3 файла шейдера. Валидация: testzip=None, структурный парсинг классов точен до EOF, NameAndType-скан CP — ни одной неразрешённой именованной ссылки (остались только имена, совпадающие с intermediary: `setShader*`, `_glBindFramebuffer`, `QUADS`, `getBuffer`). Gradle-сборка в песочнице не запускалась (нет JDK) — проверить `./gradlew build` локально.

Под вопросом при запуске:
- `RenderSystem.setShader(ShaderProgramKey)` в yarn 1.21.4 отсутствует — использован путь через `getOrCreateProgram`; если в build.8 есть перегрузка-ключ, поведение эквивалентно.
- Публичность `Framebuffer.fbo/colorAttachment` в yarn (в стабах объявлены public).
- Юниформы `ModelViewMat/ProjMat/ColorModulator` выставляются drawWithGlobalProgram, как в тестмоде Fabric; свои юниформы — до отрисовки, после `bind()`.
- При Iris включён SHADER/SIMPLE жёстко в SIMPLE (AUTO и явный SHADER).
- Панель настроек стала выше на 20px: при очень большом GUI Scale нижние кнопки могут уехать за экран.

## GUI/HUD переработка: стеклянное меню + тёмный HUD + палитра

По внешнему промту (адаптировано под style-aura): рендер-пайплайн разделён — экран настроек полностью на Liquid Glass, HUD — строгая тёмная карточка без шейдера.

GUI: `BasicPanelScreen` переписан на сетку из трёх независимых карточек («Style Aura», «Настройки HUD», «Стекло меню») с кастомными контролами (новые файлы `gui/Control`, `GlassToggle` с анимацией ползунка, `GlassSlider` с числовым значением справа, `GlassButton`, `ColorSwatch`) — ванильные ButtonWidget/SliderWidget из экрана убраны. Фон карточек — `GlassRenderer.drawCardBackground` (backdrop capture + шейдер с рефракцией/внутренней тенью/бликом, SIMPLE fallback); ванильный blur фона экрана отключён (renderBackground пуст). Статусные строки модуля/профиля/цели сохранены внутри первой карточки.

HUD: `AuraHud` рисует тёмную карточку (RoundedRectRenderer): акцентная 1px рамка, фон hudBgColor с прозрачностью hudBgOpacity, скругление hudCornerRadius 0–15, масштаб hudScale 0.5–2.0 (матрица вокруг левого верхнего угла), позиция hudX/hudY из конфига с клампом по экрану. Перетаскивание — `HudDragScreen`: панель за курсором, клик сохраняет, Esc отменяет, возврат в родительское меню.

Палитра: `ColorPaletteOverlay` — модальное окно с затемнением, вкладки HUD/Меню/Акцент, SV-квадрат (fillGradient по столбцам), полоса оттенка с ползунком, предпросмотр + #AARRGGBB, альфа-слайдер на шахматке, HEX-поле 6/8 знаков с синхронизацией, 6 пресетов, «Готово». Коммит цвета — при смене вкладки, Esc и «Готово»; сохранение в JSON — существующий ConfigManager (markDirty + flush при закрытии).

Конфиг: удалены поля стекла HUD (glassEnabled/GlassMode/glassTintColor/glassOpacity/cornerRadius/distortion*/borderHighlight/headerColor/rowColor), добавлены hudX/hudY/hudBgColor/hudBgOpacity/hudCornerRadius/hudScale и menuGlassEnabled/menuRefraction/menuInnerShadow/menuTintColor/menuOpacity/menuCornerRadius/menuBlurRadius/menuDistortion/menuHighlight/menuScale; все клампы — в sanitize(). Шейдер liquid_glass получил юниформ InnerShadow и верхний градиентный блик.

Сборка: jar пересобран конвейером (TeaVM javac + ремап intermediary + splice): 42 entries (+контролы/палитра/drag-экран, −RangeSlider/$GlassMode). Валидация: testzip=None, структурный парсинг точен, NT-скан CP чист (остался только предсуществующий getString в старом TargetSelector — в yarn-снимке yarn 1.21.4 у StringVisitable нет маппинга getString; не регрессия этого коммита, проверить в игре при наличии цели). Gradle-сборка не запускалась — проверить локально.

Под вопросом при запуске:
- Своя мини-HEX-полевина палитры (фокус всегда при открытом окне, ввод 0-9a-f) — проверить Backspace/Enter.
- Перетаскивание HUD: Screen-координаты мыши и кламп по scaledWidth/Height.
- menuScale перестраивает сетку при отпускании слайдера; при меньшем окне карточки могут уйти за экран (как раньше у панелей без скролла).
- Публичность Framebuffer.fbo/colorAttachment (как раньше).

## Полировка GUI/HUD по скриншотам из игры

Замечания по фактическому запуску и правки:
- Тогглы выглядели блобами (белый ползунок 14px на пилюле 34x18). Переделано: пилюля 36x20, ползунок 14px тёмный (#14151A) на акцентной дорожке (акцент слегка затемнён), выключенное состояние — серая дорожка с серым ползунком.
- Меню было залито фиолетовым сплошняком: тинт-микс шейдера 0.9→0.72, дефолт menuOpacity 165→120 (уже сохранённый конфиг пользователя значение не сбросит — докручивается слайдером), ослаблены edgeGlow (0.10→0.06), контурный блик (0.55→0.42), внутренняя тень (0.38→0.24, ширина 1.4→1.1) и верхний блик (0.10→0.08).
- Ползунок слайдера уезжал за край дорожки на максимуме — центр клампится в [−2px, tw−8px] от левого края.
- HUD: заголовок вплотную к верхней рамке — добавлен 1px сверху (высота карточки 59→60).

Jar пересобран тем же конвейером (42 entries), валидация CP чиста. Gradle не запускался.

## Liquid Glass переписан с нуля (v2)

Пользователь не увидел изменений от полировки — причина: сохранённый конфиг держал menuOpacity=165, а старая формула альфы в шейдере clamp(0.35+op*1.2,0,0.92) при этом давала почти непрозрачную заливку 0.92 при тинт-миксе 0.58 — карточки оставались фиолетовым монолитом независимо от правок констант. Ступень переписана целиком:

- Шейдер liquid_glass.{vsh,fsh,json} заново: честная альфа clamp(0.26+op*0.58,0,0.9), тинт-микс opacity*0.5, френель у контура, рефракция t^2 к центру, poisson-13 blur, внутренняя тень 0.22, верхний блик, контурный блик 0.35. При сохранённом opacity=165 (0.65) альфа теперь ≈0.64 и тинт ≈0.32 — стекло читается сразу.
- render/BackdropCapture, GlassShader, GlassRenderer, RoundedRectRenderer переписаны заново (та же верифицированная сигнатурная база 1.21.4): маппинг ползунков меню в юниформы изолирован в GlassRenderer (искажение 0..5 -> 0..0.8, зона краёв 14 GUI-пикселей), SIMPLE-путь использует ту же альфа-формулу.
- Дефолты свежего конфига: menuOpacity 110, menuBlurRadius 8.

Jar пересобран конвейером (42 entries), fsh в jar сверен с src побайтно, NT-скан CP чист. Gradle не запускался; на стороне пользователя обязательны пересборка и замена jar в mods (старый jar в mods даст «ничего не изменилось»).

## Фикс BackdropCapture.textureId под реальный yarn (после сборки пользователя)

Локальная gradle-сборка пользователя упала: `colorAttachment has protected access in Framebuffer` (BackdropCapture:36). В yarn 1.21.4 поле `colorAttachment` — protected, публичный доступ — геттер `getColorAttachment()` (method_30277); поле `fbo` при этом public (javac на него не ругнулся). Наш TeaVM-стаб ошибочно держал поле public — поправлен на protected+геттер. Исходник переведён на геттер, jar пересобран (42 entries, NT-скан: только method_30277). Остальной переписанный стек javac принял — других ошибок нет, т.е. прочее API соответствует yarn.

## Фикс углов RoundedRectRenderer + сброс конфига + вид как на эталонах

Диагностика по скрину пользователя (image-12): тогглы выглядели «пешками», карточки тёмной грязью, GUI «не двигался» — значения на экране (opacity 184, radius 15, hud scale 1.05) были из сохранённого конфига, а дефолты в коде их не перекрывают.

1. Баг `RoundedRectRenderer.fillRounded`: нижняя половина углов брала инсет `rows[r-1-i]` вместо `rows[i]` — нижняя половина овала была инвертирована (широкая у низа, узкая у середины). Отсюда все «пешки» ползунков и плоские снизу пилюли с самой первой версии. Исправлено в обоих местах (заливка и AA-кромка), плоская симуляция пилюли 36x18 теперь симметрична.
2. Сброс конфига: `schemaVersion` 1->2, в `sanitize()` при версии <2 один раз вызывается `resetVisualSettings()` (только визуал: стекло меню, HUD-карточка, акцент; дистанция/приоритет/условия/профиль/позиция HUD не трогаются). Плюс кнопка «Сбросить вид» в карточке «Стекло меню» (`styleaura.menu.reset_view`) — тот же сброс из GUI в любой момент. Полный сброс всего — удалить `config/style-aura.json`.
3. Эталонный вид по референсам пользователя (images 5/7): акцент по умолчанию фиолетовый 0xFF8B5CF6, тинт стекла 0xFF7C3AED, menuOpacity 80, blur 4, radius 16, highlight 30; в шейдере альфа `0.15+op*0.55` (clamp 0.85) и явная рамка по контуру цветом тинта (`borderBand`, видна при любой прозрачности); SIMPLE-путь с той же формулой альфы.

Jar пересобран конвейером (81069 б, 42 entries), NT-скан CP чист, fsh/lang в jar сверены. Gradle не запускался.
