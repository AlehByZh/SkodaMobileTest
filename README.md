# AppiumTest

Автотесты мобильного приложения **ŠKODA** на базе **Appium**, **JUnit 6**, **Allure** и **Java 21**.

## Стек технологий

- **Java**: 21
- **Сборка**: Maven
- **Мобильная автоматизация**: Appium Java Client `11.1.0`, Selenium Support `4.55.0`
- **Тестовый фреймворк**: JUnit Jupiter `6.1.3`
- **Отчётность**: Allure `3.2.0` (`allure-jupiter`, `allure-maven`, `aspectjweaver`)
- **Логирование**: `slf4j-simple` `2.0.17`

## Требования

- JDK 21
- Apache Maven
- Android SDK (переменная окружения `ANDROID_HOME` или `ANDROID_SDK_ROOT`, либо `-Dandroid.sdk=...`) и настроенный AVD-эмулятор
- Node.js и установленный в `PATH` Appium (`appium`)

## Структура проекта

```text
src/test/
├── java/org/example/
│   ├── extensions/      # JUnit-расширения (скриншоты и page source при падении)
│   ├── factory/         # Фабрика драйверов (MobileFactory, MobileCapabilities, Platform)
│   ├── infrastructure/  # Автозапуск/остановка Android-эмулятора и Appium-сервера
│   ├── screens/         # Page Object экраны приложения (BaseScreen, MainScreen, ServiceScreen, AboutScreen)
│   └── tests/           # Тестовые классы (MainTests)
└── resources/
    ├── app/             # Тестовая сборка (Skoda_1.0.16.apk)
    └── allure.properties
```

## Запуск тестов

По умолчанию `TestEnvironmentExtension` автоматически поднимает Android-эмулятор и локальный Appium-сервер перед тестами и останавливает их после завершения прогона.

### Базовый запуск

```bash
mvn test
```

### Запуск с явными параметрами

```bash
mvn test -Dandroid.avd=Pixel_7 -Dandroid.sdk=C:\Android\Sdk
```

### Запуск с внешним Appium и уже запущенным эмулятором

```bash
mvn test -Dtest.env.autostart=false -Dandroid.emulator.shutdown=false
```

### Отчёт Allure

Результаты тестов сохраняются в `target/allure-results`.

Сгенерировать и открыть отчёт:

```bash
mvn allure:serve
```

## Параметры конфигурации (`-D...`)

### Окружение и инфраструктура (`TestEnvironment`)

| Параметр | По умолчанию | Описание |
|---|---|---|
| `test.env.autostart` | `true` | Автозапуск эмулятора и Appium-сервера |
| `test.env.keepalive` | `false` | Не останавливать окружение после завершения тестов |
| `android.emulator.autostart` | `true` | Запускать эмулятор при старте окружения |
| `android.emulator.shutdown` | `true` | Останавливать эмулятор после тестов |
| `android.sdk` | `ANDROID_SDK_ROOT` / `ANDROID_HOME` | Путь к Android SDK |
| `android.avd` | `ANDROID_AVD` или единственный AVD | Имя AVD-эмулятора |
| `appium.host` | `127.0.0.1` | Хост Appium-сервера |
| `appium.port` | `4723` | Порт Appium-сервера |
| `appium.plugins` | *(пусто)* | Список плагинов Appium через запятую (например, `inspector`) |
| `appium.allow-insecure` | *(пусто)* | Список insecure-фич Appium через запятую (при плагине `inspector` автоматически добавляется `*:cors`) |
| `appium.home` | `~/.appium` | Директория `APPIUM_HOME` |

### Capabilities (`MobileCapabilities`)

| Параметр | По умолчанию | Описание |
|---|---|---|
| `app.path` | `src/test/resources/app/Skoda_1.0.16.apk` | Путь к APK-файлу |
| `android.device.name` | `Android Emulator` | Имя Android-устройства |
| `android.udid` | *(пусто)* | UDID целевого Android-устройства |
| `android.app.waitActivity` | *(пусто)* | Activity ожидания при старте приложения |
| `android.noReset` | `true` | Не сбрасывать состояние приложения между сессиями |
| `ios.app.path` | `src/test/resources/app/Skoda_1.0.16.ipa` | Путь к IPA-файлу |
| `ios.device.name` | `iPhone_11` | Имя iOS-устройства |
| `ios.udid` | *(пусто)* | UDID целевого iOS-устройства |

## Логи и артефакты

- Логи эмулятора: `target/emulator.log`
- Логи Appium-сервера: `target/appium-server.log`
- При падении теста в отчёт Allure автоматически прикладываются скриншот и XML-дерево элементов (`pageSource`).
- Технический анализ проекта и план доработок ведутся в [PROJECT_ANALYSIS.md](PROJECT_ANALYSIS.md).
