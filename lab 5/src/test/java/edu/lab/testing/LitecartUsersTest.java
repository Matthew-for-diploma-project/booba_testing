package edu.lab.testing;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.Alert;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import static org.junit.jupiter.api.Assertions.*;

/** ЛР 5. Выполнять на собственной учебной копии LiteCart 1.3.6. */
class LitecartUsersTest {
    private static final String ADMIN = LitecartSupport.adminUsername();
    private static final String ADMIN_PASSWORD = LitecartSupport.adminPassword();
    private static final String MAIN_USER = System.getProperty("test.user", "user");
    private static final URI BASE = LitecartSupport.adminBase();
    private static final By LOGIN_FORM = By.cssSelector("form[name='login_form']");
    private static final By ERROR = By.cssSelector(".notice.errors");
    private static final By SUCCESS = By.cssSelector(".notice.success");
    private static final By USER_TABLE = By.cssSelector("#content table.dataTable");
    private static final By STATUS = By.name("status");
    private WebDriver driver;
    private WebDriverWait wait;
    private final Set<String> ownedNames = new LinkedHashSet<>();
    private final String userPassword = "Lab5!" + UUID.randomUUID().toString().replace("-", "");

    @RegisterExtension
    final AfterTestExecutionCallback screenshot = context ->
        LitecartSupport.saveScreenshot(driver, context.getRequiredTestMethod().getName()
            + (context.getExecutionException().isPresent() ? "-failure" : ""));

    @BeforeAll static void checkConfiguration() {
        assertNotNull(ADMIN_PASSWORD,
            "Задайте LITECART_ADMIN_PASSWORD или admin.password в litecart.local.properties. Для локального admin по умолчанию используется учебный пароль.");
        assertFalse(ADMIN_PASSWORD.isBlank(), "Пароль администратора не задан.");
        assertNotEquals(ADMIN, MAIN_USER, "Тестовый пользователь не должен совпадать с admin.");
        assertTrue(MAIN_USER.matches("[A-Za-z0-9_]{1,32}"), "Недопустимый test.user.");
    }

    @BeforeEach void startBrowser() {
        driver = LitecartSupport.newDriver();
        wait = new WebDriverWait(driver, Duration.ofSeconds(45));
    }

    @AfterEach void cleanUp() {
        if (driver == null) return;
        try {
            if (!ownedNames.isEmpty()) {
                driver.manage().deleteAllCookies();
                login(ADMIN, ADMIN_PASSWORD);
                // Только логины, свободные до создания тестом; существующие записи не удаляются.
                for (String name : ownedNames) {
                    for (String href : userLinks(name)) {
                        driver.get(href);
                        assertEquals(name, driver.findElement(By.name("username")).getAttribute("value"));
                        driver.findElement(By.name("delete")).click();
                        wait.until(ExpectedConditions.alertIsPresent()).accept();
                        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
                    }
                    assertTrue(userLinks(name).isEmpty(), "Не удалось очистить тестовую запись " + name);
                }
            }
        } finally {
            driver.quit();
        }
    }

    @Test @DisplayName("P01–P07: полный жизненный цикл user и запрет входа до активации и после удаления")
    void fullUserLifecycle() {
        login(ADMIN, ADMIN_PASSWORD);
        createUser(MAIN_USER, false);
        assertStatus(MAIN_USER, false);
        LitecartSupport.checkpoint(driver, "01-user-created-inactive");
        logout();
        rejectedLogin(MAIN_USER, userPassword, "suspended");

        login(ADMIN, ADMIN_PASSWORD);
        bulkStatus(MAIN_USER, true);
        assertStatus(MAIN_USER, true);
        LitecartSupport.checkpoint(driver, "02-user-activated");
        logout();

        login(MAIN_USER, userPassword);
        LitecartSupport.checkpoint(driver, "03-user-login");
        logout();
        driver.get(usersUrl(1));
        wait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_FORM));
        assertTrue(driver.findElements(By.id("sidebar")).isEmpty(), "После выхода доступ остался открыт.");
        LitecartSupport.checkpoint(driver, "04-user-logout");

        login(ADMIN, ADMIN_PASSWORD);
        LitecartSupport.checkpoint(driver, "05-admin-login");
        bulkStatus(MAIN_USER, false);
        assertStatus(MAIN_USER, false);
        LitecartSupport.checkpoint(driver, "06-user-disabled");
        logout();
        rejectedLogin(MAIN_USER, userPassword, "suspended");

        login(ADMIN, ADMIN_PASSWORD);
        edit(MAIN_USER);
        driver.findElement(By.name("delete")).click();
        wait.until(ExpectedConditions.alertIsPresent()).accept();
        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
        assertTrue(userLinks(MAIN_USER).isEmpty(), "Пользователь не удалён из списка.");
        LitecartSupport.checkpoint(driver, "07-user-deleted");
        logout();
        rejectedLogin(MAIN_USER, userPassword, "could not be found");
    }

    @Test @DisplayName("N01: пустое имя при регистрации")
    void emptyUsername() { rejectedCreation("", userPassword, userPassword); }

    @Test @DisplayName("N02: пустой пароль при регистрации")
    void emptyPassword() { rejectedCreation(freshName(), "", userPassword); }

    @Test @DisplayName("N03: пустое подтверждение пароля")
    void emptyConfirmation() { rejectedCreation(freshName(), userPassword, ""); }

    @Test @DisplayName("N04: пароли не совпадают")
    void differentPasswords() { rejectedCreation(freshName(), userPassword, userPassword + "x"); }

    @Test @DisplayName("N05: вход с пустым логином")
    void emptyLoginName() { rejectedLogin("", "irrelevant", "provide a username"); }

    @Test @DisplayName("N06: неверный пароль активного пользователя")
    void wrongPassword() {
        login(ADMIN, ADMIN_PASSWORD);
        String name = freshName();
        createUser(name, true);
        logout();
        rejectedLogin(name, userPassword + "wrong", "Wrong combination");
        // Всего одна ошибка пароля: общий admin и чужие аккаунты не блокируются.
    }

    @Test @DisplayName("N07: Enable и Disable без выбора строки не меняют статус")
    void bulkActionWithoutSelection() {
        login(ADMIN, ADMIN_PASSWORD);
        String name = freshName();
        createUser(name, false);
        driver.findElement(By.name("enable")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
        assertStatus(name, false);
        bulkStatus(name, true);
        openUsers();
        driver.findElement(By.name("disable")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
        assertStatus(name, true);
    }

    @Test @DisplayName("N08: отмена подтверждения удаления сохраняет пользователя")
    void cancelDeletion() {
        login(ADMIN, ADMIN_PASSWORD);
        String name = freshName();
        createUser(name, true);
        edit(name);
        driver.findElement(By.name("delete")).click();
        Alert alert = wait.until(ExpectedConditions.alertIsPresent());
        assertFalse(alert.getText().isBlank());
        alert.dismiss();
        assertEquals(1, userLinks(name).size(), "Пользователь удалён после Cancel.");
    }

    @Test @DisplayName("N09: повторный логин должен быть отклонён, а не создавать дубликат")
    void duplicateUsername() {
        login(ADMIN, ADMIN_PASSWORD);
        String name = freshName();
        createUser(name, true);
        openNewUser();
        fillRegistration(name, userPassword, userPassword, false);
        driver.findElement(By.name("save")).click();
        // Проверка задана как требование уникальности логина. В 1.3.6 возможен FAIL.
        assertEquals(1, userLinks(name).size(), "Создан дубликат административного логина.");
    }

    private void rejectedCreation(String name, String password, String confirmation) {
        login(ADMIN, ADMIN_PASSWORD);
        if (!name.isEmpty()) {
            assertTrue(userLinks(name).isEmpty());
            ownedNames.add(name);
        }
        openNewUser();
        fillRegistration(name, password, confirmation, false);
        driver.findElement(By.name("save")).click();
        assertFalse(driver.findElements(By.name("confirmed_password")).isEmpty(),
            "Некорректная форма была принята.");
        String nativeMessage = driver.findElement(By.name("username")).getDomProperty("validationMessage");
        assertTrue(!notice(ERROR).isBlank() || (nativeMessage != null && !nativeMessage.isBlank()),
            "Нет сообщения о серверной или браузерной ошибке.");
        if (!name.isEmpty()) assertTrue(userLinks(name).isEmpty(), "Некорректная запись сохранена.");
    }

    private void createUser(String name, boolean enabled) {
        assertTrue(userLinks(name).isEmpty(), "Логин уже занят. Не удаляйте чужую запись: смените test.user.");
        ownedNames.add(name);
        openNewUser();
        fillRegistration(name, userPassword, userPassword, enabled);
        driver.findElement(By.name("save")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
        assertEquals(1, userLinks(name).size(), "Новая учётная запись не появилась.");
    }

    private void fillRegistration(String name, String password, String confirmation, boolean enabled) {
        fill("username", name);
        fill("password", password);
        fill("confirmed_password", confirmation);
        WebElement checkbox = driver.findElement(STATUS);
        if (checkbox.isSelected() != enabled) checkbox.click();
        assertEquals(enabled, checkbox.isSelected());
    }

    private void openNewUser() {
        openUsers();
        driver.findElement(By.cssSelector("#content a[href*='doc=edit_user']:not([href*='user_id='])")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("confirmed_password")));
    }

    private void login(String username, String password) {
        openLogin();
        fill("username", username);
        fill("password", password);
        driver.findElement(By.name("login")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("sidebar")));
        assertTrue(notice(SUCCESS).contains(username), "Не подтверждён вход под нужным логином.");
    }

    private void rejectedLogin(String username, String password, String expected) {
        openLogin();
        fill("username", username);
        fill("password", password);
        driver.findElement(By.name("login")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(ERROR));
        assertTrue(notice(ERROR).contains(expected), "Не получено ожидаемое сообщение об отказе.");
        assertFalse(driver.findElements(LOGIN_FORM).isEmpty());
        driver.get(usersUrl(1));
        wait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_FORM));
        assertTrue(driver.findElements(By.id("sidebar")).isEmpty(), "Отказ не закрыл доступ к панели.");
    }

    private void logout() {
        driver.findElement(By.cssSelector("#sidebar a[href*='logout.php']")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_FORM));
    }

    private void bulkStatus(String name, boolean enabled) {
        edit(name);
        String id = queryValue(driver.getCurrentUrl(), "user_id");
        assertNotNull(id);
        // Список может содержать несколько страниц; находим именно страницу нужной строки.
        for (int page = 1; page <= 1000; page++) {
            driver.get(usersUrl(page));
            wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
            List<WebElement> boxes = driver.findElements(By.name("users[" + id + "]"));
            if (!boxes.isEmpty()) {
                if (!boxes.get(0).isSelected()) boxes.get(0).click();
                driver.findElement(By.name(enabled ? "enable" : "disable")).click();
                wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
                return;
            }
            assertFalse(driver.findElements(By.cssSelector("#content .dataTable tr.row")).isEmpty(),
                "Строка пользователя не найдена.");
        }
        fail("Слишком много страниц пользователей.");
    }

    private void assertStatus(String name, boolean enabled) {
        edit(name);
        assertEquals(enabled, driver.findElement(STATUS).isSelected(), "Неверный статус пользователя.");
    }

    private void edit(String name) {
        List<String> links = userLinks(name);
        assertEquals(1, links.size(), "Ожидается ровно одна учётная запись " + name);
        driver.get(links.get(0));
        wait.until(ExpectedConditions.visibilityOfElementLocated(STATUS));
    }

    private List<String> userLinks(String username) {
        List<String> result = new ArrayList<>();
        int lastPage = 1;
        for (int page = 1; page <= lastPage; page++) {
            assertTrue(lastPage <= 1000, "Некорректная пагинация.");
            driver.get(usersUrl(page));
            wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
            for (WebElement a : driver.findElements(By.cssSelector("#content a[href*='user_id=']"))) {
                if (a.getText().trim().equals(username)) result.add(a.getAttribute("href"));
            }
            for (WebElement a : driver.findElements(By.cssSelector("#content a[href*='page=']"))) {
                String href = a.getAttribute("href");
                String n = queryValue(href, "page");
                if (n != null && n.matches("[0-9]+") && "users".equals(queryValue(href, "doc"))) {
                    lastPage = Math.max(lastPage, Integer.parseInt(n));
                }
            }
        }
        return result;
    }

    private void openUsers() {
        driver.get(usersUrl(1));
        wait.until(ExpectedConditions.visibilityOfElementLocated(USER_TABLE));
    }
    private void openLogin() {
        driver.get(BASE.resolve("login.php?language=en").toString());
        wait.until(ExpectedConditions.visibilityOfElementLocated(LOGIN_FORM));
    }
    private String usersUrl(int page) {
        return BASE.resolve("index.php?app=users&doc=users&language=en&page=" + page).toString();
    }
    private void fill(String name, String value) {
        WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(By.name(name)));
        element.clear();
        element.sendKeys(value);
        if (!name.contains("password")) assertEquals(value, element.getAttribute("value"));
    }
    private String notice(By selector) {
        return driver.findElements(selector).stream().map(e -> e.getDomProperty("textContent"))
            .reduce("", (a, b) -> a + " " + b).trim();
    }
    private static String freshName() {
        return "lab5_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
    private static String queryValue(String url, String key) {
        String query = URI.create(url).getRawQuery();
        if (query == null) return null;
        for (String pair : query.split("&")) {
            String[] p = pair.split("=", 2);
            if (URLDecoder.decode(p[0], StandardCharsets.UTF_8).equals(key)) {
                return p.length == 2 ? URLDecoder.decode(p[1], StandardCharsets.UTF_8) : "";
            }
        }
        return null;
    }
}
