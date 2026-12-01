# Конвенции проекта AppiumTest

Документ выведен из фактического кода (`MainTests`, `screens/*`, `factory/*`, `infrastructure/*`,
`extensions/*`), а не из пожеланий: всё перечисленное ниже уже соблюдается в проекте, кроме явно
помеченного раздела 11 «долг». Когда конвенция и код расходятся — это баг в одном из них, а не повод
выбирать по вкусу.

## 1. Слои и ответственность

| Слой | Пакет | Что знает | Чего не делает |
|---|---|---|---|
| Тесты | `org.example.tests` | сценарий, что проверить | не знает локаторов, не ждёт элементы |
| Экраны | `org.example.screens` | локаторы и действия конкретного экрана | не проверяет (не бросает ассерты) |
| Драйвер | `org.example.factory` | платформа, capabilities, создание драйвера | не знает про экраны |
| Окружение | `org.example.infrastructure` | эмулятор, Appium, процессы, логи | не знает про тесты |
| Диагностика | `org.example.extensions` | скриншот и page source при падении | не влияет на результат теста |

Правило: проверка живёт в тесте, знание UI — в page object. Экран никогда не решает, «успех» это или нет.

## 2. Имена

- Тестовый класс: `<Тема>Tests` (`MainTests`) — обязательный суффикс, иначе surefire его не найдёт.
  Один тестовый класс на функциональную область, не на экран.
- Page object: `<Экран>Screen` (`MainScreen`, `ServiceScreen`, `AboutScreen`), всегда `extends BaseScreen`.
- Метод теста: `camelCase`, заканчивается на `Test`; действие — `<что>ButtonTest` (`serviceButtonTest`),
  проверка — `check<Что>Test` (`checkLawInfoCardTest`).
- Метод page object: действие — `click<Элемент>()` и возвращает `this`; проверка — `is<Элемент>Visible()`
  и возвращает `boolean`.
- Поле-локатор: `private WebElement`, имя — существительное без суффиксов (`serviceButton`, `lawInfoCard`,
  `skodaFamilyImage`).
- Константа: `private static final` + `UPPER_SNAKE` (`TIMEOUT`, `LAW_INFO_TITLE`).

## 3. Тестовый класс

- На классе: `@Epic("...")` по-русски и `@ExtendWith(TestEnvironmentExtension.class)` — окружение
  поднимается и гасится один раз на класс.
- Диагностика: `@RegisterExtension` с лямбдой на поле драйвера, чтобы extension видел актуальный
  экземпляр, а не значение, зафиксированное при конструировании:
  ```java
  @RegisterExtension
  ScreenshotOnFailureExtension screenshotOnFailure = new ScreenshotOnFailureExtension(() -> driver);
  ```
- Драйвер — поле класса, создаётся в `@BeforeEach`, гасится в `@AfterEach` с проверкой на `null`
  (падение в `setUp` не должно превращаться в `NullPointerException` в `tearDown`).
- Page objects создаются в `@BeforeEach` от того же драйвера и хранятся в полях.
- Метод теста: `@Test`, затем `@DisplayName` по-русски, формулировка «Проверка …».
- Один тест — один сценарий. Никакого состояния между тестами и зависимости от порядка выполнения:
  драйвер, экраны и приложение начинаются заново.
- Проверки: только JUnit `assertTrue(условие, "сообщение")`, где сообщение по-русски объясняет,
  **что именно не так** («На странице "Сервис" не отображается карточка "Калькулятор ТО"»).
- Голый `assert` запрещён: без `-ea` он молча пропускается, и тест зелёный при сломанном UI.
- `Thread.sleep` в тестах запрещён; всю работу с ожиданиями берёт на себя page object.

## 4. Page object

- Конструктор: `public <Экран>Screen(AppiumDriver driver) { super(driver); }`. Инициализация
  `PageFactory` — только в `BaseScreen`.
- Каждый локатор — `private WebElement` с комментарием-названием элемента:
  ```java
  //Карточка Записаться на сервис
  @FindBy(id = "ru.skoda.service:id/cardViewOneEntryToTheService")
  private WebElement entryServiceCard;
  ```
- Локатор по умолчанию — `resource-id` (`@FindBy(id = ...)`). Текст и `className` — крайний случай,
  см. раздел 10.
- Элемент вне экрана ищется скроллом, а не «попыткой достучаться»:
  `@AndroidFindBy(uiAutomator = "new UiScrollable(new UiSelector()...).scrollIntoView(new UiSelector()...")`.
  Для горизонтальных списков — `.setAsHorizontalList()`.
- Действие всегда через ожидание и с чейнингом:
  ```java
  @Step("Тап на кнопку Сервис")
  public MainScreen clickServiceButton() {
      waitClickable(serviceButton).click();
      return this;
  }
  ```
  Сигнатура `@Step` — русская, начинается с «Тап на …»; у проверки — «Проверка …».
- Проверка возвращает `boolean` и ничего не бросает:
  - видимость: `return waitVisible(element).isDisplayed();`
  - содержимое: `return waitVisible(toolbarTitle).getText().trim().equalsIgnoreCase(LAW_INFO_TITLE);`
- Методы, которые не используются тестами, не пишутся «на будущее»: мёртвый page object — это
  непроверенный код (см. раздел 11).
- `driver.findElement(...)` в page object запрещён: иначе теряются ожидания и `@Step`-обёртки.
- Если проверок у экрана ещё нет, экран всё равно создаётся только в том тесте, где нужен.

## 5. Ожидания и таймауты

- Единственный таймаут — `BaseScreen.TIMEOUT` = 10 с; новые константы таймаутов не вводятся.
- Неявных ожиданий нет: `AppiumFieldDecorator(driver, Duration.ZERO)`. Это осознанно — implicit wait
  складывается с explicit и делает время падения непредсказуемым.
- Только явные ожидания и только через `BaseScreen`: `waitVisible()` / `waitClickable()`.
  Тест не создаёт `WebDriverWait` и не держит собственных условий.
- Ожидание «элемент на месте, но не тот экран» не лечится увеличением таймаута — правится локатор
  или условие проверки.

## 6. Драйвер и capabilities

- Платформа — только `enum Platform`, никаких строк: `MobileFactory.getDriver(Platform.ANDROID)`.
  Для конкретной платформы в коде — `getAndroidDriver()` / `getIosDriver()`.
- Все capabilities — в `MobileCapabilities`, тесты их не трогают и не переопределяют.
- Адрес сервера — `http://127.0.0.1:4723/`, base path `/` (не `/wd/hub`); порт меняется системным
  свойством `appium.port`, а не правкой кода.
- Драйвер типизируется как `AppiumDriver`; приведение к `AndroidDriver` делается только там, где
  действительно нужен Android-специфичный API.

## 7. Окружение, настройки, логирование

- Жизненный цикл окружения — только через `@ExtendWith(TestEnvironmentExtension.class)`
  (`beforeAll` → `ensureStarted`, `afterAll` → `shutdownAfterClass`). Тесты не запускают Appium и эмулятор
  сами и не завершают их.
- Любая настройка — системное свойство с дефолтом: `System.getProperty("android.avd")`,
  `Boolean.parseBoolean(System.getProperty("test.env.keepalive", "false"))`. Хардкод пути, порта или
  имени девайса недопустим; новые свойства описываются в javadoc `TestEnvironment` и в `README.md`.
- Логирование — `java.util.logging`: `private static final Logger LOG = Logger.getLogger(Класс.class.getName())`.
  Сообщения по-русски, лямбда `LOG.info(() -> ...)` там, где строка собирается из вычислений.
- Любой запущенный процесс освобождается: `stop()` идемпотентен, `finally`/shutdown hook страхует
  падение JVM. Тест не должен оставлять эмулятор, Appium или `node` после прогона.
- Вывод процессов пишется в `target/*.log`; при ошибке старта в исключение добавляется хвост лога,
  а не голая «timeout».
- Ошибка конфигурации — `IllegalStateException` с подсказкой, каким свойством её исправить
  («… Укажите нужный через -Dandroid.avd=<имя>»).
- Классы инфраструктуры — `final` и с приватным конструктором, если это утилита без состояния
  (`TestEnvironment`); пакет-приватные классы (`AppiumServer`, `AndroidEmulator`) не светятся наружу.

## 8. Allure

- На классе `@Epic`, на методе `@DisplayName`, на действиях и проверках `@Step` — всё по-русски,
  потому что попадает в отчёт и читается людьми.
- Вложения (скриншот, page source) добавляет только `ScreenshotOnFailureExtension`, в момент исключения.
  Тесты и page objects `Allure.addAttachment` не вызывают.
- `@Feature`, `@Story`, `@Severity`, `@Owner`, `@TmsLink` пока не используются — это известный долг,
  при добавлении придерживаться русских значений, как у `@Epic`/`@DisplayName`.

## 9. Язык и стиль кода

- Имена типов, методов, полей и переменных — английские; всё, что видит пользователь или читает
  в отчёте (display name, шаг, сообщение ассерта, лог), — русское.
- Javadoc — по-русски и только там, где объясняется **почему** так сделано
  (`BaseScreen`, `ScreenshotOnFailureExtension`, `TestEnvironment`). Очевидное не комментируется.
- Комментарий над локатором — короткое название элемента, как в UI.
- 4 пробела, фигурные скобки всегда, ранний выход вместо вложенных `if`.
- Java 21: `var` для локальных переменных, switch-выражения, `List.of`/`toList()`, `Duration`, `Path`.
  Классические циклы и `Vector`/`Hashtable` не используются.
- Импорты — явные, без `*` (кроме `org.junit.jupiter.api.*` в тестах, который уже принят).
- Форматирование не автоматизировано (нет spotless/checkstyle), поэтому единый стиль держится вручную.

## 10. Чего не делать

- не спать (`Thread.sleep`) и не крутить свои `while`-ожидания — только `waitVisible`/`waitClickable`;
- не включать implicit wait — он ломает предсказуемость таймаутов;
- не проверять голым `assert` и не оставлять ассерты в page objects;
- не искать элемент по тексту для проверки: `text()` чувствителен к регистру, локали и версии
  приложения. Текст сверяется в коде через `getText()` (как `AboutScreen.isLawInfoScreenVisible()`),
  а нужный текст — константа;
- не строить локатор на `className` (`android.widget.ImageButton` совпадает с первым подходящим
  элементом на экране) — только `resource-id` или UiAutomator-селектор;
- не хранить драйвер и экраны в статике и не переиспользовать их между тестами;
- не зашивать в код пути, имена устройств и версии — только свойства с дефолтами;
- не добавлять методы page object, не покрытые тестами;
- не дублировать текст шага в `@DisplayName`: display name описывает сценарий, `@Step` — действие.

## 11. Где код пока расходится с конвенциями (долг)

Это не «так принято», а список известных отступлений, которые нужно устранить:

1. `MobileCapabilities` — жёсткий `deviceName` и абсолютный путь к APK вместо свойства с дефолтом
   (нарушает раздел 7).
2. Мёртвые локаторы и методы: `MainScreen.sideMenuButton` (по `className`), `clickHelpRoadCard`,
   `clickDealersCard`, `clickProfileCard`, `clickEntryServiceCard`, `clickProfileButton`;
   `ServiceScreen.manualsButton`, `clickServiceCalculatorCard`, `clickBodyRepairCard`, `clickWarrantyButton`.
3. `AboutScreen.skodaFamilyCard` ищет карточку через `text("ŠKODA FAMILY")` в UiSelector — для юр. условий
   уже вынесено в константу и сверяется в коде, здесь ещё нет.
4. `org.example.infrastructure` — фактическое имя пакета; в `AGENTS.md` он местами назван `infra`.
5. Комментарии локаторов без пробела после `//` и опечатка «Казовной ремонт» в `ServiceScreen`.
6. `@Severity`/`@Feature`/`@Story` отсутствуют — отчёт Allure плоский.
7. `ServiceScreen.isCalculatorVisible()` называется как проверка одного элемента, а используется как
   признак «экран Сервис открыт»; для новых проверок брать явное имя (`isScreenOpened()`).

## 12. Чеклист для нового теста

- [ ] экран, в котором живёт сценарий, уже есть в `screens` (иначе новый `<Экран>Screen extends BaseScreen`);
- [ ] локаторы — `resource-id` или UiScrollable, с комментарием-названием;
- [ ] действие — `click…()` с `@Step` по-русски и `waitClickable`;
- [ ] проверка — `is…Visible()` c `waitVisible` и `boolean`, без ассертов;
- [ ] тест: `@Test` + `@DisplayName` по-русски, `assertTrue` с объясняющим сообщением;
- [ ] состояние не переживает тест, `@AfterEach` гасит драйвер с null-guard;
- [ ] `mvn test -Dtest=<Класс>#<метод>` проходит, а в Allure у шага читаемый русский текст.
