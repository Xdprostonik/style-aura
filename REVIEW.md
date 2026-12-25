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
