# AppiumTest — UI-тесты приложения Škoda

Автотесты Android-приложения Škoda (`ru.skoda.service`): Appium + Java 21 + JUnit 6 + Allure.
Тесты гоняют реальный APK на эмуляторе: открывают экраны «Главная», «Сервис», «O ŠKODA» и проверяют навигацию.

## Стек

| Компонент | Версия |
|---|---|
| Java | 21 (`maven.compiler.release`) |
| Appium сервер | 4.0.2 + `uiautomator2` 10.4.1 (Node 26 LTS) |
| Appium Java Client | 10.1.0 |
| JUnit | 6.1.3 (BOM, требует Java 17+) |
| Allure | 2.34.0 (`@Step` через `aspectjweaver` как `-javaagent`) |
| Сборка | Maven 3.9+, surefire 3.5.3 |

## Что нужно на машине

- JDK 21 и Maven 3.9+ в `PATH` (проверено на Corretto 21.0.7 / Maven 3.9.6). Maven wrapper в проекте нет.
- Node.js 26 LTS (Appium 4 требует `^22.22.2 || ^24.15.0 || >=26`, проверено на Node 26.14.0) и
  Appium 4.x с драйвером UiAutomator2 (проверено на Appium 4.0.2 + `uiautomator2@10.4.1`):
  ```powershell
  npm install -g appium@latest
  appium driver install uiautomator2
  ```
- Плагины не обязательны: `appium.plugins` по умолчанию пустой. `appium-dashboard@2.0.3` с Appium 4
  несовместим (peer `appium ^2`) и больше не используется — старый режим `--use-plugins=appium-dashboard`
  работал только на Appium 2. Вместо него — официальный плагин Inspector (2026.11.6, поддерживает Appium 4):
  ```powershell
  appium plugin install inspector
  ```
  Включается на один прогон: `mvn test -Dappium.plugins=inspector`, UI — `http://127.0.0.1:4723/inspector`,
  вкладка «Attach to Session». CORS для страницы инспектора добавляется автоматически.
- Android SDK (`ANDROID_SDK_ROOT` / `ANDROID_HOME`) и хотя бы один AVD.
- APK `src/test/resources/app/Skoda_1.0.16.apk` (лежит в репозитории). Путь к нему в
  `MobileCapabilities.java` сейчас **абсолютный** — после клонирования в другую папку его нужно поправить.

## Быстрый старт

```powershell
mvn test
```

Эмулятор и Appium поднимаются автоматически, если ничего не запущено:

1. стартует AVD (единственный найденный; иначе `-Dandroid.avd=<name>`) и ждётся `sys.boot_completed=1`;
2. стартует Appium (без плагинов по умолчанию) и ждётся `/status` = 200;
3. после класса Appium (свой процесс) и эмулятор гасятся — в том числе эмулятор, запущенный до тестов.

Холодный прогон — ~1,5 минуты, тёплый — ~1 минута (4 теста, драйвер создаётся на каждый тест).
Логи: `target/appium-server.log`, `target/emulator.log`.

## Команды

```powershell
mvn test                                        # весь набор
mvn test -Dtest=MainTests                       # один класс
mvn test -Dtest=MainTests#serviceButtonTest     # один тест
mvn test -Dtest.env.autostart=false             # использовать уже запущенные Appium/эмулятор
mvn test -Dandroid.emulator.shutdown=false      # оставить эмулятор живым после тестов
mvn test -Dandroid.avd=Honor-practicum_API_33   # явно указать AVD
mvn test -Dappium.plugins=inspector             # Appium Inspector на время прогона
mvn allure:serve                                # собрать и открыть отчёт
```

Отчёт лежит в `target/allure-results`; посмотреть без Maven:
`.\.allure\allure-2.29.0\bin\allure.bat serve target\allure-results`.
У упавших тестов в отчёт прикладываются скриншот и `page source`.

## Настройки (системные свойства Maven)

| Свойство | По умолчанию | Что делает |
|---|---|---|
| `test.env.autostart` | `true` | `false` — не запускать Appium/эмулятор, использовать работающие |
| `test.env.keepalive` | `false` | `true` — не гасить окружение после класса |
| `android.emulator.autostart` | `true` | `false` — никогда не запускать эмулятор |
| `android.emulator.shutdown` | `true` | `false` — не гасить эмулятор после класса |
| `appium.host` / `appium.port` | `127.0.0.1` / `4723` | адрес Appium (base path `/`, не `/wd/hub`) |
| `appium.plugins` | пусто | список плагинов через запятую (`--use-plugins`); должны быть установлены и совместимы с Appium 4 |
| `appium.allow-insecure` | пусто | insecure-фичи через запятую; при `inspector` всегда добавляется `*:cors` |
| `android.avd` | авто / `ANDROID_AVD` | имя AVD |
| `android.sdk` | `ANDROID_SDK_ROOT` / `ANDROID_HOME` | путь к Android SDK |

## Структура

```
src/test/java/org/example/
├── tests/MainTests.java              # 4 теста: навигация, «Юридические условия», «ŠKODA FAMILY»
├── screens/                          # page objects (PageFactory, нулевой implicit wait)
│   ├── BaseScreen.java               #   waitVisible() / waitClickable() — 10 с
│   ├── MainScreen.java
│   ├── ServiceScreen.java
│   └── AboutScreen.java
├── factory/                          # драйвер и capabilities
│   ├── Platform.java                 #   enum ANDROID / IOS
│   ├── MobileFactory.java            #   getDriver(Platform), getAndroidDriver(), getIosDriver()
│   └── MobileCapabilities.java       #   deviceName, automationName, путь к APK
├── infrastructure/                   # авто-запуск окружения (эмулятор + Appium)
└── extensions/                       # скриншот и page source в Allure при падении
```

Проверки живут в тестах (`assertTrue` с русским сообщением), page objects только отвечают на вопрос
`is...Visible()`.

## Ограничения

- Работает только Android: iOS-ветка (`getIosDriver()`, `Skoda_1.0.16.ipa`) не используется и файла `.ipa` в
  репозитории нет.
- Локаторы привязаны к русской сборке приложения; элементы вне экрана ищутся через
  `UiScrollable.scrollIntoView(...)`.
- Драйвер создаётся и гасится на каждый тест, поэтому каждый тест — это новая сессия с переустановкой APK.

Подробный разбор состояния проекта и плана работ — в `ANALYSIS.md`, правила для агентов и разработчиков —
в `AGENTS.md`, конвенции кода тестов и page objects — в `CONVENTIONS.md`. Пошаговый сценарий для агента
(«добавь тест», «поправь локатор») — в скилле `.opencode/skills/skoda-appium-tests/SKILL.md`.
