# Анализ проекта AppiumTest

Дата: 2026-11-20. Документ фиксирует состояние до правок, что уже исправлено и что осталось.
Проект: UI-тесты Android-приложения Škoda (`ru.skoda.service`) на Appium + Java 21 + JUnit 6 + Allure.

## 1. Общая картина

| Что | Файл | Объём |
|---|---|---|
| Тесты | `src/test/java/org/example/tests/MainTests.java` | 4 теста: навигация, 2 карточки «O ŠKODA» |
| Page Objects | `screens/MainScreen`, `ServiceScreen`, `AboutScreen` | локаторы + действия |
| Инфраструктура | `factory/MobileFactory`, `factory/MobileCapabilities` | создание драйвера, капабилити |
| Сборка | `pom.xml` | surefire + Allure + AspectJ agent |
| Бинарник | `src/test/resources/app/Skoda_1.0.16.apk` | 21 МБ, в git |

`src/main` отсутствует — для test-only проекта это нормально.

**Сильные стороны:** разделение тестов и локаторов, чейнинг (`return this`), `@Step` для шагов,
`WebDriverWait` вместо `Thread.sleep`, `driver.quit()` в `@AfterEach`, изоляция состояния (драйвер на тест),
имена тестов по шаблону `*Tests`, русские `@DisplayName`.

**Последний зафиксированный прогон** (до правок): `Tests run: 4, Failures: 0, Errors: 1`, 47.7 с.
Падал `checkLawInfoCardTest` — таймаут на локаторе
`...toolbarTitle).text("ЮРИДИЧЕСКИЕ УСЛОВИЯ")` (`AboutScreen.java:30`), 23 с на один тест.

## 2. Что исправлено

### 2.1. Падающий тест «Юридические условия»

Причина: проверка экрана была зашита в `UiSelector` с точным текстом заголовка в верхнем регистре.
`text()` чувствителен к регистру, локали и версии приложения, поэтому заголовок перестал совпадать.

Как сейчас: локатор берёт элемент по стабильному `resource-id` (`ru.skoda.service:id/toolbarTitle`),
а текст заголовка сверяется в коде без учёта регистра (`AboutScreen.isLawInfoScreenVisible()`).
Заодно текст «ЮРИДИЧЕСКИЕ УСЛОВИЯ» вынесен в константу и переиспользован в `UiScrollable`-локаторе карточки.

> Проверить на устройстве: если на реальном экране заголовок называется иначе (например,
> «Юридические условия» в нижнем регистре или другой текст), тест продолжит падать, но уже с понятным
> сообщением и скриншотом. Тогда константу `LAW_INFO_TITLE` нужно привести к фактическому тексту
> либо заменить проверку на признак контента страницы (как сделано для «ŠKODA FAMILY» через `backgroundImageFamily`).

### 2.2. Проверки и ассерты

- Голый `assert` (работает только с `-ea`, иначе тест «зелёный» при сломанном UI) заменён на JUnit `assertTrue`
  с осмысленными сообщениями — `MainTests`.
- Ассерты убраны из page objects: методы `check...IsVisible()` стали предикатами
  `isEntryServiceCardVisible()`, `isCalculatorVisible()`, `isLawInfoScreenVisible()`, `isSkodaFamilyScreenVisible()`.
  Проверка — ответственность теста, экран только отвечает на вопрос.

### 2.3. Ожидания

- Неявных ожиданий больше нет: `AppiumFieldDecorator(driver, 10s)` заменён на `Duration.ZERO`.
  Раньше неявное ожидание (10 с) складывалось с явным (5 с), отсюда 23 с на один упавший тест.
- Появился `BaseScreen`: общая инициализация PageFactory и два явных ожидания —
  `waitVisible()` (10 с) и `waitClickable()` (10 с). Все действия экранов идут через них.
- Дублирование `driver` + `PageFactory.initElements(...)` в каждом экране устранено.

### 2.4. Диагностика падений

- Новый `extensions/ScreenshotOnFailureExtension` (`TestExecutionExceptionHandler`): в момент исключения
  прикладывает в Allure скриншот и `page source`. Драйвер в этот момент ещё жив, `@AfterEach` не успел его закрыть.
- `tearDown()` защищён от `null`: если `setUp` не смог создать сессию, тест больше не маскирует причину
  `NullPointerException`.

### 2.5. Зависимости

- JUnit откатан с milestone `6.1.0-M1` на стабильный `5.13.4` (в локальном `~/.m2` есть и агрегатор, и BOM,
  так что оффлайн-сборка работает). Позже обновлён до стабильного `6.1.3` — см. 2.11.
- Свойство `junit5.version` переименовано в `junit.version`; версия `junit-jupiter` убрана из `<dependencies>`
  и берётся из импортированного `junit-bom`.
- Убран дубль `maven.compiler.source/target` + `<release>` в плагине: осталось одно свойство
  `maven.compiler.release=21`, `encoding` берётся из `project.build.sourceEncoding`.

**Проверка:** `mvn -o clean test-compile` → BUILD SUCCESS (8 классов). Прогон `mvn test` не выполнялся:
Appium-сервер на `127.0.0.1:4723` не запущен, `adb`/эмулятор в текущем окружении недоступны.

### 2.6. Авто-запуск окружения: эмулятор + Appium (исторически — с плагином dashboard)

Добавлен `org.example.infra.*`: тесты больше не требуют ручного запуска Appium и эмулятора.

- `TestEnvironmentExtension` (`@ExtendWith` на тестовом классе) в `beforeAll` поднимает окружение, в `afterAll` — гасит.
- `AndroidEmulator`: если ни одного устройства нет онлайн, запускает `emulator -avd <name>` и ждёт `sys.boot_completed=1`;
  AVD берётся из `-Dandroid.avd`, `ANDROID_AVD` или подхватывается автоматически, если он единственный;
  остановка — `adb emu kill`.
- `AppiumServer`: запускает `appium --address --port` (плюс `--use-plugins=<список>`, если задан
  `appium.plugins`; по умолчанию плагинов нет), проверяет, что перечисленные плагины установлены
  (`appium plugin list --installed`), и ждёт готовности `/status` (200).
- Гасятся **только** процессы, запущенные тестами: внешний Appium переиспользуется и остаётся жить. Эмулятор же
  гасится всегда, даже если он был запущен до тестов (см. 2.8). Плюс shutdown hook на случай падения JVM.
- Логи `target/appium-server.log` и `target/emulator.log`; при ошибке старта в сообщение попадает хвост лога.
- Плагин `appium-dashboard` (npm-пакет `appium-dashboard`, не `appium-dashboard-plugin`) когда-то был установлен
  на машине; upstream он архивирован в пользу `appium-device-farm`. **Начиная с Appium 4 плагин не используется**
  (несовместим с `appium ≥3`) — см. 2.12.

Управление через системные свойства: `test.env.autostart=false` (использовать внешнее окружение),
`test.env.keepalive=true` (не гасить после класса), `appium.port`, `appium.plugins`, `android.avd`, `android.sdk`.
Исторически проверялось на Appium 2.12.2 + `uiautomator2@3.9.1` + `appium-dashboard@2.0.3`: дашборд отдавал HTTP 200.
Актуальная связка — Appium 4.0.2 + `uiautomator2@10.4.1` без плагинов (2.12); для отладки — плагин `inspector` (2.13).

### 2.7. Путь к `aspectjweaver` в `argLine` резолвится Maven'ом, а не угадывается

Раньше `argLine` собирался строкой
`-javaagent:"${settings.localRepository}/org/aspectj/aspectjweaver/${aspectj.version}/aspectjweaver-${aspectj.version}.jar"`:
путь предполагал стандартную раскладку `~/.m2` и наличие jar'а на месте.

Как сейчас (`pom.xml`):

- `org.aspectj:aspectjweaver` объявлен обычной зависимостью со `scope=test` и версией `${aspectj.version}`;
- `maven-dependency-plugin:3.6.1`, execution `resolve-aspectjweaver-path` (goal `properties`, фаза `initialize`,
  `includeGroupIds=org.aspectj`, `includeArtifactIds=aspectjweaver`) резолвит артефакт и кладёт его абсолютный путь
  в свойство проекта `org.aspectj:aspectjweaver:jar`;
- surefire использует `-javaagent:"${org.aspectj:aspectjweaver:jar}"`, то есть фактический путь к jar
  в том репозитории, который реально настроен (`-Dmaven.repo.local`, mirror, CI-кэш), а не хардкод;
- плагинная зависимость surefire на `aspectjweaver` убрана — источник версии теперь один (project dependency).

**Проверка:** `mvn -o -B clean test-compile` → BUILD SUCCESS; в `mvn -o -B -X -Dtest=MainTests
-Dtest.env.autostart=false test` surefire пишет
`(s) argLine = -javaagent:"C:\Users\...\.m2\repository\org\aspectj\aspectjweaver\1.9.24\aspectjweaver-1.9.24.jar"`
и форкает JVM с этим агентом. Тесты в этом прогоне падают только на `java.net.ConnectException`
(Appium намеренно не запускался), ошибок загрузки агента нет.

### 2.8. Эмулятор гасится после тестов всегда, в том числе запущенный вручную

Раньше `stopAll()` выходил сразу при `test.env.autostart=false`, а объект эмулятора создавался только в ветке
автозапуска — поэтому эмулятор, открытый до прогона (Android Studio, ярлык AVD) или запущенный при
`autostart=false`, оставался висеть после тестов.

Как сейчас (`TestEnvironment`, `AndroidEmulator`):

- `TestEnvironment.ensureStarted()` при `autostart=false` не поднимает ни Appium, ни эмулятор, но находит уже
  работающий эмулятор (`externalEmulator()`, поиск терпим к отсутствию SDK/неоднозначному AVD) и запоминает его;
- `stopAll()` больше не проверяет `AUTOSTART` и гасит эмулятор в конце класса всегда;
- `AndroidEmulator.stop()` ориентируется на adb-серийники `emulator-*`: `adb emu kill` не уходит на подключённый
  физический телефон, а ожидание исчезновения устройства не растягивается на 60 с из-за чужого девайса;
- оставить эмулятор живым можно явно: `-Dandroid.emulator.shutdown=false` или `-Dtest.env.keepalive=true`;
- внешний Appium-сервер по-прежнему не трогается.

**Проверка (два сценария):**

1. эмулятор запущен вручную (`emulator -avd Honor-practicum_API_33`), затем `mvn test -Dtest.env.autostart=false`
   (Appium не поднят, тесты падают на `ConnectException`): в логе `Найден внешний эмулятор — после тестов он будет
   остановлен` → `Остановка эмулятора` → `Эмулятор остановлен`, после прогона `adb devices` пуст и процессов
   `emulator`/`qemu-system` нет;
2. обычный `mvn test` с холодного старта: `Tests run: 4, Failures: 0, Errors: 0`, в конце
   `Остановка эмулятора` → `Эмулятор остановлен`, после прогона не остаётся ни эмулятора, ни Appium, ни `node`.

### 2.9. Платформа драйвера — enum вместо магической строки

Раньше `MobileFactory.getDriver(String browser)` сравнивал строку с `"ANDROID"`/`"IOS"`, а неизвестное значение
приводило к `IllegalStateException` только в рантайме. Параметр назывался `browser`, хотя обозначает платформу.

Как сейчас:

- новый `org.example.factory.Platform` — `enum Platform { ANDROID, IOS }`;
- `getDriver(Platform platform)` — `switch` по константам без `default` (компилятор требует покрыть все варианты),
  `null` отсекается `Objects.requireNonNull` с сообщением «Платформа не задана»;
- `MainTests.setUp()` вызывает `MobileFactory.getDriver(Platform.ANDROID)`, опечатка в имени платформы
  теперь ловится компиляцией, а не прогоном.

**Проверка:** `mvn -o -B clean test-compile` → BUILD SUCCESS (15 классов).

### 2.10. `README.md` вместо одной строки

Раньше в README было одно предложение о назначении проекта; всё, что нужно для запуска, приходилось искать
в `AGENTS.md` и `pom.xml`.

Как сейчас (`README.md`):

- стек с версиями из `pom.xml` (Java 21, Appium Java Client 10.1.0, JUnit 6.1.3, Allure 2.34.0, surefire 3.5.3);
- требования к машине и разовая установка Appium и драйвера UiAutomator2 (плагины не нужны);
- быстрый старт `mvn test` с описанием того, что тесты сами поднимают и гасят, где логи и дашборд;
- команды (`-Dtest`, `-Dtest.env.autostart=false`, `-Dandroid.emulator.shutdown=false`, `-Dandroid.avd`,
  `mvn allure:serve`) и таблица системных свойств — те же значения, что в `AGENTS.md`;
- структура пакетов и ограничения (только Android, локаторы под русскую сборку, драйвер на каждый тест,
  абсолютный путь к APK);
- ссылки на `ANALYSIS.md` и `AGENTS.md` вместо дублирования подробностей.

### 2.11. JUnit 5.13.4 → 6.1.3

`junit.version` обновлён до последней стабильной версии `6.1.3` (релиз 07.08.2026; `6.2.0-M1` — milestone,
поэтому не берётся). Правка в `pom.xml` — одна строка свойства, остальное подтягивается из `junit-bom`.

Что проверил перед обновлением:

- JUnit 6 требует Java 17+ (в проекте `maven.compiler.release=21`) и Maven Surefire/Failsafe **не ниже 3.0.0** —
  в проекте 3.5.3, бампать не нужно;
- пакеты `org.junit.jupiter.api.*` не менялись, поэтому тесты и расширения (`@ExtendWith`,
  `@RegisterExtension`, `assertTrue`) правок не потребовали;
- `junit-platform-launcher` нужной версии Maven подтягивает сам из BOM (`junit-platform-* 6.1.3`).

**Проверка (сеть была доступна, артефакты скачались с Maven Central):**

- `mvn -B clean test-compile` → BUILD SUCCESS (15 классов);
- `mvn -B test` (эмулятор и Appium поднялись сами) → `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0,`
  `Time elapsed: 116.2 s`, эмулятор и Appium после прогона остановлены.

Замечание: в локальном `~/.m2` до прогона не было `6.1.3`, поэтому первый прогон должен идти **без** `-o`.
Побочное: в консоли появились предупреждения `SLF4J(W): No SLF4J providers were found` — это отсутствие
логирования (пункт 11), к JUnit не относится.

### 2.12. Appium 2.12.2 → 4.0.2, Node 22.11 → 26 LTS

Исходно: Appium 2.12.2, `uiautomator2@3.9.1`, `appium-dashboard@2.0.3`, Node 22.11.0.

Почему нельзя было ограничиться `npm install -g appium@latest`:

- Appium **4.0.2** требует Node `^22.22.2 || ^24.15.0 || >=26` — установленный 22.11.0 не подходил
  (даже Appium 3.9.1 требует `^22.12`);
- драйвер `uiautomator2@3.9.1` объявляет `peerDependencies: appium ^2.4.1`, поэтому обновление падало
  с `ERESOLVE`; актуальный драйвер — `10.4.1` (`peer appium ^4.0.0-beta.8`);
- `appium-dashboard` последний раз обновлялся в 2024 и объявляет `peer appium ^2.0.0-beta.46` — с Appium 3/4
  он несовместим, апстрим архивирован. Значит дашборд из окружения уходит.

Что сделано:

- Node обновлён до **26.14.0** пакетом `OpenJS.NodeJS.LTS` через winget (MSI, требует UAC);
- `npm install -g appium@4.0.2` → `appium -v` = `4.0.2`;
- драйвер переустановлен: `appium driver uninstall uiautomator2` → `install uiautomator2@10.4.1`;
- попутно удалены `espresso@3.5.1` и плагин `images@3.0.22`: оба требовали `appium ^2` и валили разрешение
  зависимостей, проекту они не нужны;
- плагин `appium-dashboard` удалён; в `TestEnvironment` значение `appium.plugins` по умолчанию стало пустым,
  а `TestEnvironment`/`AppiumServer` логируют дашборд-URL только если плагин явно запрошен
  (при пустом списке — «Appium готов», «Окружение готово»);
- для Appium 3+ и 4 по-прежнему работает любая совместимая связка: `-Dappium.plugins=<id>` плюс
  `appium plugin install --source=npm <пакет>`.

**Проверка:** `mvn -B test` → `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`, 79.0 с (на Appium 2.12.2
было 116 с), эмулятор и Appium после прогона остановлены; `appium -v` → `4.0.2`,
`appium driver list --installed` → `uiautomator2@10.4.1`, `node -v` → `v26.14.0`.

Ограничение: вернуть дашборд можно только откатом на Appium 2.x; на Appium 4 его заменяет плагин Inspector (2.13).

### 2.13. Замена dashboard: плагин `inspector`

После перехода на Appium 4 (2.12) дашборд прогонов пропал. Рассмотренные замены:

- **`appium-inspector-plugin`** — официальный веб-инспектор Appium, `peer appium ^3 || ^4`; выбран.
- **Appium Inspector (десктоп)** — тот же инспектор отдельным окном, без плагина на сервере;
  требует установки на каждую машину (`winget install AppiumDevelopers.AppiumInspector`).
- **`appium-device-farm@12.0.2`** — функциональный аналог дашборда (устройства, live-screen, сессии),
  но объявляет `peer appium ^3.0.0`; под Appium 4 пока не встаёт. Репозиторий живой — вариант на будущее.
- **`scrcpy`** — только зеркало экрана эмулятора, без дерева элементов и команд; дополнение, не замена.

Что сделано:

- установлен `inspector@2026.11.6` (`appium plugin install inspector`);
- в `AppiumServer` добавлен флаг `--allow-insecure=<appium.allow-insecure>`; при включённом `inspector`
  `TestEnvironment` принудительно добавляет `*:cors` — без него Appium 4 блокирует запросы со страницы
  `/inspector`; при желании пользователь добавляет `*:session_discovery` (список активных сессий);
- `AppiumServer.dashboardUrl()` заменён на `inspectorUrl()`, логи пишут `Appium готов. Inspector: ...`
  и `Окружение готово. Inspector: ...` вместо dashboard-URL.

**Проверка:** `appium --use-plugins=inspector --allow-insecure=*:cors` → `GET /inspector` = 200,
title «Appium Inspector»; `mvn test -Dtest=MainTests#serviceButtonTest -Dappium.plugins=inspector`
→ 1 тест зелёный, в логе `плагины [inspector], allow-insecure *:cors` и ссылка на инспектор.

Ограничение: это инспектор, а не монитор прогонов — таймлайна всех сессий и списка устройств «из коробки»
нет (сессии видны через `Attach to Session`). Для «настоящего дашборда» ждать поддержки Appium 4
в `appium-device-farm`.

### 2.14. Git-гигиена: `.idea` вне индекса, `.allure/` в `.gitignore`

В индексе оставались три файла IDE (`.idea/.gitignore`, `.idea/misc.xml`, `.idea/vcs.xml`), хотя каталог
`.idea` уже был в `.gitignore`: `misc.xml` переписывался при каждом открытии проекта и висел в `git status`
как «modified». Дистрибутив Allure CLI (`.allure/`, 39,4 МБ) не был проигнорирован — первый `git add .`
закоммитил бы десятки мегабайт.

- `git rm --cached -r .idea` — файлы остались на диске, но перестали отслеживаться;
- в `.gitignore` добавлена строка `.allure/` (рядом с `target/`), чтобы «сырой» `git add .` её не захватил.

**Проверка:** `git check-ignore -v .allure .idea/misc.xml` — оба пути матчатся правилами; `git status`
больше не показывает `.idea` как изменённый и `.allure` как неотслеживаемый.

## 3. Что осталось (по приоритету)

### 🔴 Критично

1. **Абсолютный путь к APK** — `MobileCapabilities.java:15`
   (`C:\Program Files\Cygwin\...\Skoda_1.0.16.apk`). Перенос репозитория или CI ломает запуск.
   Нужен путь относительно `project.basedir` или системное свойство `-Dapp.path` с дефолтом.
2. **21 МБ APK в git.** `git count-objects` → 19.88 MiB, паков нет. Бинарник в истории навсегда.
   Вынести в Git LFS или в шаг скачивания.
3. **iOS — мёртвая ветка.** `MobileCapabilities.getIosCapabilities()` ссылается на отсутствующий
   `Skoda_1.0.16.ipa`, `getIosDriver()` не вызывается. Либо реализовать, либо удалить.

### 🟠 Существенно

4. **Драйвер на каждый тест = полная переустановка/перезапуск приложения.** 4 теста → ~48 с, ~12 с на сессию.
   Варианты: `appPackage`/`appActivity` без `setApp` + `noReset`, либо переиспользование драйвера на класс.
5. **Много мёртвого кода в page objects** (не покрыто тестами, на реальном UI не проверено):
   `MainScreen` — `clickEntryServiceCard`, `clickHelpRoadCard`, `clickProfileCard`, `clickDealersCard`,
   `clickProfileButton`, `sideMenuButton` (локатор по `className` — самый хрупкий из возможных);
   `ServiceScreen` — `manualsButton` (локатор есть, метод не используется), `clickServiceCalculatorCard`,
   `clickBodyRepairCard`, `clickWarrantyButton`. Либо покрыть тестами, либо удалить.
6. **Хрупкие локаторы по кириллическому тексту** в `AboutScreen` (`text("ŠKODA FAMILY")`,
   `text("ЮРИДИЧЕСКИЕ УСЛОВИЯ")`) — зависят от локали приложения и регистра. Идеально — стабильные `resource-id`.
7. ~~**Магическая строка платформы:** `MobileFactory.getDriver(String browser)` с `"ANDROID"`/`"IOS"`.~~
   **Исправлено** — `enum Platform`, `getDriver(Platform)`, см. 2.9.
8. **Неполные капабилити:** нет `newCommandTimeout`, `udid`, `platformVersion`, `appWaitActivity`,
   `autoGrantPermissions`. Имя устройства `sdk_gphone_x86_64` захардкожено — лучше env-переменная с дефолтом.

### 🟡 Гигиена и процесс

9. ~~**Git-мусор:** `.idea` целиком в `.gitignore`, но `.idea/misc.xml` закоммичен и постоянно «modified» →
   `git rm --cached -r .idea`. Каталог `.allure/` (дистрибутив CLI) не игнорируется — риск коммита на десятки МБ.~~
   **Исправлено** — `.idea` целиком убран из индекса, `.allure/` добавлен в `.gitignore`, см. 2.14.
10. ~~**`README.md` — одна строка.**~~ **Исправлено** — полноценный README (стек, установка, запуск,
    свойства, структура, ограничения), см. 2.10.
11. **Нет CI, `maven-enforcer-plugin`, линтера/форматтера, логирования (slf4j).**
12. **Покрытие и Allure-метаданные:** 4 теста, нет негативных сценариев и `@ParameterizedTest`;
    из Allure только `@Epic`/`@DisplayName`/`@Step` — нет `@Feature`, `@Story`, `@Severity`, `@Owner`, `@TmsLink`,
    поэтому отчёт получается плоским.

## 4. Как проверить правки

```powershell
# окружение (эмулятор + Appium) поднимается само; плагины не нужны
mvn test                                              # весь набор
mvn test -Dtest=MainTests#checkLawInfoCardTest        # только починенный тест
mvn test -Dtest.env.autostart=false                   # использовать уже запущенный Appium/эмулятор (эмулятор всё равно гасится)
mvn test -Dandroid.emulator.shutdown=false            # оставить эмулятор открытым после тестов
mvn test -Dandroid.avd=Honor-practicum_API_33         # явно указать AVD
mvn allure:serve                                      # отчёт (скриншот и page source — у упавших тестов)
```

Проверка версий на машине: `appium -v` (4.0.2), `appium driver list --installed` (`uiautomator2@10.4.1`),
`node -v` (26.14.0).

Фактический результат прогона (эмулятор и Appium запущены тестами с нуля):
`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 129.1 s`, после прогона процессы не остаются:
эмулятор гасится (`adb devices` пуст, нет `emulator`/`qemu-system`), Appium и `node` тоже завершены.

## 5. Изменённые файлы

```
src/test/java/org/example/screens/BaseScreen.java                       (новый)
src/test/java/org/example/extensions/ScreenshotOnFailureExtension.java  (новый)
src/test/java/org/example/infrastructure/TestEnvironment.java                    (новый, эмулятор гасится всегда, в т.ч. внешний)
src/test/java/org/example/infrastructure/TestEnvironmentExtension.java           (новый)
src/test/java/org/example/infrastructure/AndroidEmulator.java                    (новый, остановка по серийнику emulator-*)
src/test/java/org/example/infrastructure/AppiumServer.java                       (новый)
src/test/java/org/example/infrastructure/Os.java                                 (новый)
src/test/java/org/example/infrastructure/LogTail.java                            (новый)
src/test/java/org/example/factory/Platform.java                          (новый, enum платформы)
src/test/java/org/example/factory/MobileFactory.java                    (getDriver(Platform) вместо строки)
src/test/java/org/example/tests/MainTests.java                          (assertTrue, extension, guard в tearDown, @ExtendWith, Platform.ANDROID)
src/test/java/org/example/screens/MainScreen.java                       (BaseScreen, isEntryServiceCardVisible)
src/test/java/org/example/screens/ServiceScreen.java                    (BaseScreen, isCalculatorVisible)
src/test/java/org/example/screens/AboutScreen.java                      (локатор заголовка, предикаты)
pom.xml                                                                 (JUnit 6.1.3, junit.version, release 21, aspectjweaver через dependency:properties)
AGENTS.md                                                               (окружение, структура, команды, резолв aspectjweaver)
README.md                                                               (стек, установка, запуск, свойства, структура)
CONVENTIONS.md                                                          (конвенции тестов и page objects)
```
