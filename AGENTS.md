# AGENTS.md

Mobile UI tests for the Skoda app (`ru.skoda.service`): Maven + Java 21 + Appium Java client + JUnit 6 + Allure.
Everything lives in `src/test/java`; there is no `src/main`, no CI, no Maven wrapper, and no lint/format/typecheck config — compilation is the only static gate.

## Prerequisites (AGENTS would otherwise fail silently or hang)

- Appium 4.x and the UiAutomator2 driver installed (`appium driver install uiautomator2`, verified with Appium 4.0.2 + `uiautomator2@10.4.1`). Appium 4 needs Node `^22.22.2 || ^24.15.0 || >=26` (machine runs Node 26 LTS). The server (`http://127.0.0.1:4723/`, base path `/`, not the old `/wd/hub`) is started **automatically** by the tests, see below.
- No Appium plugins are required. `appium.plugins` defaults to empty; if you name plugins, they must be installed (`appium plugin install inspector` / `--source=npm <name>`) and compatible with Appium 4. `appium-dashboard@2.0.3` is **not** compatible (peer `appium ^2`) and is no longer used — the old `--use-plugins=appium-dashboard` / `http://127.0.0.1:4723/dashboard` setup required Appium 2. Its replacement is the official `inspector` plugin (verified 2026.11.6): `mvn test -Dappium.plugins=inspector`, then open `http://127.0.0.1:4723/inspector` and use **Attach to Session**; the server always adds `*:cors` for it.
- Android SDK (`ANDROID_SDK_ROOT`/`ANDROID_HOME`) with an AVD. The AVD is auto-detected when exactly one exists; otherwise pass `-Dandroid.avd=<name>`. The emulator is started and stopped by the tests.
- Device names and capabilities are hardcoded in `src/test/java/org/example/factory/MobileCapabilities.java`; edit them there, not in tests.
- The APK is referenced by an **absolute** path (`MobileCapabilities.java:15`). Cloning or moving the repo breaks `setApp` until that path is updated. The iOS capability points to `Skoda_1.0.16.ipa`, which is not in the repo, and only `ANDROID` is wired up in tests.
- JDK 21 and Maven 3.9+ on `PATH` (verified with Corretto 21.0.7 / Maven 3.9.6). No `./mvnw`.

## Test environment lifecycle

`infrastructure` (registered on the test class via `@ExtendWith`) runs once per class:

1. starts the emulator if no device is online and waits for `sys.boot_completed=1`;
2. starts Appium (no plugins by default) and waits for `/status` to return 200;
3. after the class stops the Appium server it started and **always shuts the emulator down** — including one that was already running before the tests (a device is killed via `adb emu kill`, then the emulator processes are awaited and force-killed). An externally started Appium server is reused and left alone. Opt out with `-Dandroid.emulator.shutdown=false` or `-Dtest.env.keepalive=true`.

Logs: `target/appium-server.log`, `target/emulator.log`. Startup failures are reported with the log tail, so a missing plugin or a broken AVD shows the reason instead of a bare timeout.

| System property | Default | Meaning |
|---|---|---|
| `test.env.autostart` | `true` | `false` = use an already running Appium/emulator, start nothing (the emulator is still shut down afterwards) |
| `test.env.keepalive` | `false` | `true` = do not stop the environment after the class |
| `android.emulator.shutdown` | `true` | `false` = leave the emulator running after the class (Appium is still stopped) |
| `android.emulator.autostart` | `true` | `false` = never start the emulator, only use one that is already running |
| `appium.host` / `appium.port` | `127.0.0.1` / `4723` | server address |
| `appium.plugins` | empty | comma-separated plugin list passed as `--use-plugins` (all must be installed and Appium 4 compatible) |
| `appium.allow-insecure` | empty | comma-separated insecure features (`--allow-insecure`); `*:cors` is added automatically when `inspector` is enabled |
| `android.avd` | auto / `ANDROID_AVD` | AVD name |
| `android.sdk` | `ANDROID_SDK_ROOT` / `ANDROID_HOME` | SDK path |

## Commands

```powershell
mvn test                                        # full suite; emulator + Appium start automatically (~1-2 min cold, ~1 min warm)
mvn test -Dtest=MainTests                       # one class
mvn test -Dtest=MainTests#serviceButtonTest     # one test method
mvn test -Dtest.env.autostart=false             # use a manually started Appium/emulator (emulator is shut down afterwards)
mvn test -Dandroid.emulator.shutdown=false      # keep the emulator running after the class
mvn test -Dandroid.avd=Honor-practicum_API_33   # explicit AVD
mvn test -Dappium.plugins=inspector             # Appium Inspector for the duration of the run
```

Allure results are written to `target/allure-results` (set in `src/test/resources/allure.properties` and the `allure-maven` config). View them with either:

```powershell
mvn allure:serve
.\.allure\allure-2.29.0\bin\allure.bat serve target\allure-results
```

`.allure/` is a downloaded Allure CLI distribution; it is untracked and gitignored (`.allure/` in `.gitignore`) — never commit it.

## Structure

- `org.example.tests.MainTests` — the only test class. A driver is created per test in `@BeforeEach` and quit in `@AfterEach`, so every test relaunches/cleans the app; don't add cross-test state.
- `org.example.screens.*` — page objects built with Selenium `PageFactory` + `AppiumFieldDecorator`. All of them extend `BaseScreen`, which sets up PageFactory with **zero** implicit wait and provides `waitVisible()` / `waitClickable()` (10 s). Don't reintroduce implicit waits: they stack with explicit ones and make timeouts unpredictable.
- Screen methods that check something return `boolean` (`is...Visible()`); assertions live in tests (`assertTrue` with a Russian message).
- `org.example.factory.*` — `MobileFactory.getDriver(Platform.ANDROID)` / `getAndroidDriver()` / `getIosDriver()` plus the capabilities above.
- `org.example.infrastructure.*` — `TestEnvironment` (emulator + Appium), `AndroidEmulator`, `AppiumServer`, and the JUnit `TestEnvironmentExtension`.
- `org.example.extensions.*` — `ScreenshotOnFailureExtension` attaches a screenshot and `page source` to Allure for every failed test.
- Locators are Android resource ids / UiAutomator selectors tied to the Russian build. Offscreen elements use `@AndroidFindBy(uiAutomator = "new UiScrollable(...).scrollIntoView(...)")`; plain id lookup fails until scrolled, so keep that pattern.
- Test names end in `Tests` (`*Tests` is a surefire default pattern). Allure `@Epic` / `@DisplayName` / `@Step` strings are Russian and user-visible — write new ones in Russian to stay consistent.
- Assertion style: JUnit `assertTrue` with a message everywhere. Never use bare Java `assert` — it is silently skipped without `-ea`.
- `.opencode/skills/skoda-appium-tests/SKILL.md` — project agent skill: step-by-step workflow for adding/fixing tests (locators, page objects, run commands, pitfalls), mirrors `CONVENTIONS.md`.

## Locator gotchas

- `text(...)` in a `UiSelector` is case- and locale-sensitive: `text(\"ЮРИДИЧЕСКИЕ УСЛОВИЯ\")` broke the "Юридические условия" test while the screen was fine. `AboutScreen` therefore finds `toolbarTitle` by id and compares `getText()` case-insensitively; do the same instead of matching text in the selector.
- `className = "android.widget.ImageButton"` (`MainScreen.sideMenuButton`) matches the first image button on screen — treat it as fragile and prefer resource ids.

The surefire `argLine` injects `aspectjweaver` as a `-javaagent`; its path is not hardcoded — `maven-dependency-plugin:properties`
runs in `initialize` and exposes the resolved jar as `${org.aspectj:aspectjweaver:jar}`, so the agent follows whatever local
repository/mirror is in use. Keep `aspectjweaver` declared as a `test`-scope dependency in `pom.xml`, otherwise the property
stays unresolved and `mvn test` fails to start the JVM. Allure `@Step` reporting depends on this agent.
