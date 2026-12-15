package edu.lab.testing;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.opentest4j.TestAbortedException;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** ЛР 6. Поиск списков элементов в собственной учебной копии LiteCart 1.3.6. */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LitecartListsTest {
    static final String NEAREST_ROW_XPATH = "ancestor::tr[1]";
    static final String TRANSLATION_SELECTION_UNAVAILABLE =
        "SKIPPED: в Search Translations этой версии LiteCart отсутствует «выбрать всё». "
        + "Проверка массового выбора не выполнена. HTML enabled управляет текстом перевода, а не выбором записи.";
    private static final By TABLE = By.cssSelector("#content table.dataTable");
    private static final By ROWS = By.cssSelector("#content table.dataTable tr.row");
    private static final By MASTER = By.cssSelector(".dataTable .checkbox-toggle, .dataTable tr.header input[type='checkbox']");
    private static final By ZONE_CODES = By.cssSelector("#table-zones input[type='hidden'][name$='[code]']");
    private static final Map<String, String> CANADA = canada();
    private WebDriver driver;
    private WebDriverWait wait;

    @RegisterExtension
    final AfterTestExecutionCallback screenshot = context -> {
        Throwable failure = context.getExecutionException().orElse(null);
        String suffix = failure instanceof TestAbortedException ? "-skipped" : failure != null ? "-failure" : "";
        LitecartSupport.saveScreenshot(driver, context.getRequiredTestMethod().getName() + suffix);
    };

    @BeforeAll static void checkConfiguration() {
        String password = LitecartSupport.adminPassword();
        assertTrue(password != null && !password.isBlank(),
            "Задайте LITECART_ADMIN_PASSWORD или admin.password в litecart.local.properties.");
    }

    @BeforeEach void login() {
        driver = LitecartSupport.newDriver();
        wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        driver.get(LitecartSupport.adminBase().toString());
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("username")));
        fill("username", LitecartSupport.adminUsername());
        fill("password", LitecartSupport.adminPassword());
        driver.findElement(By.name("login")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("sidebar")));
    }

    @AfterEach void closeBrowser() {
        if (driver != null) driver.quit();
    }

    @Test @Order(1) @DisplayName("L06-01: Users — общее число, Enabled и выбор всех записей")
    void usersCountAndSelectAll() throws IOException {
        Set<String> ids = new HashSet<>();
        int[] counts = new int[2];
        List<String> report = new ArrayList<>();
        report.add("page,total,enabled");
        int pages = visitListing("users", "users", "", page -> {
            List<WebElement> rows = driver.findElements(ROWS);
            int enabled = 0;
            for (WebElement row : rows) {
                WebElement checkbox = row.findElement(By.cssSelector("input[type='checkbox'][name^='users[']"));
                assertTrue(ids.add(checkbox.getDomProperty("value")), "Пользователь повторился на разных страницах.");
                // В исходном users.inc.php status=0 помечается классом semi-transparent.
                if (!List.of(row.getDomAttribute("class").split("\\s+")).contains("semi-transparent")) enabled++;
            }
            counts[0] += rows.size();
            counts[1] += enabled;
            report.add(page + "," + rows.size() + "," + enabled);
            List<WebElement> checkboxes = driver.findElements(By.cssSelector("form[name='users_form'] tr.row input[type='checkbox']"));
            verifySelectAll(driver.findElements(MASTER), checkboxes, page == 1 ? "users-selected" : null);
        });
        assertEquals(footerCount(), counts[0], "Подсчитаны не все пользователи.");
        report.add("TOTAL," + counts[0] + "," + counts[1]);
        writeReport("users.csv", report);
        System.out.printf("Users: total=%d, enabled=%d, disabled=%d, pages=%d%n", counts[0], counts[1], counts[0]-counts[1], pages);
        LitecartSupport.checkpoint(driver, "users-counted");
    }

    @Test @Order(2) @DisplayName("L06-02a: Translations — подсчёт чек-боксов на всех страницах")
    void translationsCount() throws IOException {
        int[] totals = new int[3];
        Set<String> recordIds = new HashSet<>();
        List<String> report = new ArrayList<>();
        report.add("page,records,table_checkboxes,filter_checkboxes,all_checkboxes");
        int pages = visitListing("translations", "search", "&modules=true", page -> {
            List<WebElement> rows = driver.findElements(ROWS);
            for (WebElement row : rows) {
                String id = row.findElement(By.cssSelector("input[type='hidden'][name$='[id]']")).getDomProperty("value");
                assertTrue(recordIds.add(id), "Страница переводов посчитана повторно.");
            }
            int inTable = driver.findElements(By.cssSelector("form[name='translation_form'] table input[type='checkbox']")).size();
            int inFilters = driver.findElements(By.cssSelector("form[name='search_form'] input[type='checkbox']")).size();
            int all = driver.findElements(By.cssSelector("#content input[type='checkbox']")).size();
            totals[0] += inTable;
            totals[1] += inFilters;
            totals[2] += all;
            report.add(page + "," + rows.size() + "," + inTable + "," + inFilters + "," + all);
        });
        report.add("TOTAL," + recordIds.size() + "," + totals[0] + "," + totals[1] + "," + totals[2]);
        writeReport("translations.csv", report);
        System.out.printf("Translations: pages=%d, records=%d, table checkboxes=%d, filter checkboxes=%d, all checkboxes=%d%n",
            pages, recordIds.size(), totals[0], totals[1], totals[2]);
        LitecartSupport.checkpoint(driver, "translations-counted");
    }

    @Test @Order(3) @DisplayName("L06-02b: Translations — выбор всех записей, если функция доступна")
    void translationsSelectAll() throws IOException {
        driver.get(url("translations", "search", "&page=1&modules=true"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(TABLE));
        int masters = driver.findElements(MASTER).size();
        if (masters == 0) {
            writeReport("translations-select-all.txt", List.of("Status: SKIPPED", TRANSLATION_SELECTION_UNAVAILABLE));
            System.out.println(TRANSLATION_SELECTION_UNAVAILABLE);
        } else {
            // Обновляем результат до проверки, чтобы не оставить PASS от прошлого запуска при сбое.
            writeReport("translations-select-all.txt", List.of("Status: STARTED"));
        }
        requireTranslationMaster(masters);
        int pages = visitListing("translations", "search", "&modules=true", page -> {
            // HTML enabled — настройка содержимого перевода, а не флажок выбора записи.
            List<WebElement> selection = driver.findElements(By.cssSelector(
                "form[name='translation_form'] tr.row input[type='checkbox']:not([name$='[html]'])"));
            verifySelectAll(driver.findElements(MASTER), selection, null);
        });
        writeReport("translations-select-all.txt", List.of("Status: PASS", "Pages checked: " + pages));
    }

    static void requireTranslationMaster(int count) {
        assumeTrue(count > 0, TRANSLATION_SELECTION_UNAVAILABLE);
        assertEquals(1, count, "На странице найдено несколько общих переключателей записей.");
    }

    @Test @Order(4) @DisplayName("L06-03: Countries — 13 провинций и территорий Канады")
    void addAllCanadianRegions() throws IOException {
        driver.get(url("countries", "edit_country", "&country_code=CA"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("table-zones")));
        Map<String, String> before = readZones();
        assertTrue(CANADA.keySet().containsAll(before.keySet()),
            "В Канаде уже есть нестандартные коды областей. Проверь их вручную; тест их не удаляет.");
        int added = 0;
        for (Map.Entry<String, String> region : CANADA.entrySet()) {
            if (before.containsKey(region.getKey())) continue;
            fill("zone[code]", region.getKey());
            fill("zone[name]", region.getValue());
            driver.findElement(By.name("add_zone")).click();
            int expected = before.size() + ++added;
            wait.until(d -> d.findElements(ZONE_CODES).size() == expected);
        }
        assertEquals(CANADA.size(), driver.findElements(ZONE_CODES).size(), "Добавлены не все области.");
        LitecartSupport.checkpoint(driver, "canada-before-save");
        saveAndWait(TABLE);
        WebElement canada = driver.findElement(By.cssSelector("#content tr.row a[href*='country_code=CA']"))
            .findElement(By.xpath(NEAREST_ROW_XPATH));
        assertEquals(13, Integer.parseInt(canada.findElements(By.xpath("./td")).get(5).getText().trim()),
            "В списке Countries неверное число областей Канады.");
        driver.get(url("countries", "edit_country", "&country_code=CA"));
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("table-zones")));
        Map<String, String> saved = readZones();
        assertEquals(CANADA.keySet(), saved.keySet(), "После сохранения изменился набор кодов областей.");
        assertEquals(before.size() + added, saved.size(), "Число сохранённых областей не равно исходному плюс добавленные.");
        for (Map.Entry<String, String> region : CANADA.entrySet()) {
            String expectedName = before.getOrDefault(region.getKey(), region.getValue());
            assertEquals(expectedName, saved.get(region.getKey()), "Не сохранилось название " + region.getKey());
        }
        writeReport("canada.txt", List.of("Country: CA", "Before: " + before.size(), "Added: " + added, "After: " + saved.size()));
        System.out.printf("Canada: before=%d, added=%d, saved=%d%n", before.size(), added, saved.size());
        LitecartSupport.checkpoint(driver, "canada-saved");
    }

    @Test @Order(5) @DisplayName("L06-04: Pages — Head Title и Meta Description для каждого элемента")
    void fillSeoForEveryPage() throws IOException {
        Map<String, String> links = new LinkedHashMap<>();
        visitListing("pages", "pages", "", page -> {
            for (WebElement row : driver.findElements(ROWS)) {
                WebElement link = row.findElement(By.cssSelector("a[href*='pages_id=']"));
                String href = link.getDomProperty("href");
                assertNull(links.put(queryValue(href, "pages_id"), href), "Страница встретилась дважды.");
            }
        });
        assertEquals(footerCount(), links.size(), "Собраны не все элементы Pages.");
        assertFalse(links.isEmpty(), "В Pages нет записей для выполнения задания.");
        List<String> backup = new ArrayList<>(List.of("page_id,field,old_value"));
        List<String> report = new ArrayList<>(List.of("page_id,fields,filled"));
        int totalFilled = 0;
        for (Map.Entry<String, String> page : links.entrySet()) {
            driver.get(page.getValue());
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[name^='head_title[']")));
            List<WebElement> fields = driver.findElements(By.cssSelector("input[name^='head_title['], input[name^='meta_description[']"));
            assertFalse(fields.isEmpty(), "SEO-поля не найдены.");
            Map<String, String> expected = new LinkedHashMap<>();
            int filled = 0;
            for (WebElement field : fields) {
                String name = field.getDomAttribute("name");
                String old = field.getDomProperty("value");
                backup.add(csv(page.getKey()) + "," + csv(name) + "," + csv(old));
                String value = old;
                if (old.isBlank()) {
                    String language = name.substring(name.indexOf('['));
                    String title = driver.findElement(By.name("title" + language)).getDomProperty("value").trim();
                    if (title.isEmpty()) title = "Page " + page.getKey();
                    value = name.startsWith("head_title[") ? title + " | LiteCart" : "Read " + title + " in our LiteCart store.";
                    field.clear();
                    field.sendKeys(value);
                    filled++;
                }
                expected.put(name, value);
            }
            writeReport("pages-before.csv", backup); // Резервные значения записываются до Save.
            if (filled > 0) saveAndWait(TABLE);
            driver.get(page.getValue());
            wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input[name^='head_title[']")));
            for (Map.Entry<String, String> field : expected.entrySet()) {
                assertEquals(field.getValue(), driver.findElement(By.name(field.getKey())).getDomProperty("value"),
                    "Поле " + field.getKey() + " страницы " + page.getKey() + " не сохранилось.");
            }
            totalFilled += filled;
            report.add(page.getKey() + "," + fields.size() + "," + filled);
            writeReport("pages.csv", report);
        }
        System.out.printf("Pages: processed=%d, newly filled fields=%d%n", links.size(), totalFilled);
        LitecartSupport.checkpoint(driver, "pages-seo-saved");
    }

    private int visitListing(String app, String doc, String extra, IntConsumer action) {
        driver.get(url(app, doc, "&page=1" + extra));
        Set<Integer> visited = new HashSet<>();
        while (true) {
            wait.until(ExpectedConditions.visibilityOfElementLocated(TABLE));
            int page = Integer.parseInt(queryValue(driver.getCurrentUrl(), "page"));
            assertTrue(visited.add(page), "Зацикливание пагинации.");
            action.accept(page);
            String next = null;
            for (WebElement link : driver.findElements(By.cssSelector("#content .pagination a[href]"))) {
                String href = link.getDomProperty("href");
                String value = queryValue(href, "page");
                if (value != null && value.equals(String.valueOf(page + 1))) {
                    next = href;
                    break;
                }
            }
            if (next == null) return visited.size();
            assertEquals(app, queryValue(next, "app"));
            assertEquals(doc, queryValue(next, "doc"));
            driver.get(next);
        }
    }

    private void verifySelectAll(List<WebElement> master, List<WebElement> checkboxes, String screenshotName) {
        assertEquals(1, master.size(), "Не найден единственный общий переключатель записей.");
        assertFalse(checkboxes.isEmpty(), "Нет записей для проверки общего переключателя.");
        List<Boolean> initial = checkboxes.stream().map(WebElement::isSelected).toList();
        try {
            for (WebElement checkbox : checkboxes) if (checkbox.isSelected()) checkbox.click();
            master.get(0).click();
            assertTrue(checkboxes.stream().allMatch(WebElement::isSelected), "Общий переключатель выбрал не все записи.");
            if (screenshotName != null) LitecartSupport.checkpoint(driver, screenshotName);
            master.get(0).click();
            assertTrue(checkboxes.stream().noneMatch(WebElement::isSelected), "Повторное нажатие не сняло выбор всех записей.");
        } finally {
            for (int i = 0; i < checkboxes.size(); i++) {
                if (checkboxes.get(i).isSelected() != initial.get(i)) checkboxes.get(i).click();
            }
        }
    }

    private Map<String, String> readZones() {
        Map<String, String> result = new LinkedHashMap<>();
        for (WebElement code : driver.findElements(ZONE_CODES)) {
            String name = code.findElement(By.xpath(NEAREST_ROW_XPATH))
                .findElement(By.cssSelector("input[type='hidden'][name$='[name]']")).getDomProperty("value");
            assertNull(result.put(code.getDomProperty("value"), name), "В областях уже есть повторяющийся код.");
        }
        return result;
    }

    private void saveAndWait(By destination) {
        WebElement save = driver.findElement(By.name("save"));
        save.click();
        wait.until(ExpectedConditions.stalenessOf(save));
        List<WebElement> errors = driver.findElements(By.cssSelector(".notice.errors"));
        assertTrue(errors.isEmpty(), "LiteCart вернул ошибку сохранения: " + errors.stream().map(WebElement::getText).toList());
        wait.until(ExpectedConditions.visibilityOfElementLocated(destination));
    }

    private int footerCount() {
        String footer = driver.findElement(By.cssSelector("#content table.dataTable tr.footer")).getText().trim();
        return Integer.parseInt(footer.replaceFirst("(?s).*?([0-9]+)\\s*$", "$1"));
    }

    private void fill(String name, String value) {
        WebElement element = driver.findElement(By.name(name));
        element.clear();
        element.sendKeys(value);
    }

    private String url(String app, String doc, String extra) {
        return LitecartSupport.adminBase().resolve("?app=" + app + "&doc=" + doc + extra).toString();
    }

    static String queryValue(String url, String key) {
        String query = URI.create(url).getRawQuery();
        if (query == null) return null;
        for (String item : query.split("&")) {
            String[] pair = item.split("=", 2);
            if (URLDecoder.decode(pair[0], StandardCharsets.UTF_8).equals(key)) {
                return pair.length > 1 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "";
            }
        }
        return null;
    }

    private static String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static void writeReport(String filename, List<String> lines) throws IOException {
        Path folder = Path.of("target", "results");
        Files.createDirectories(folder);
        Files.write(folder.resolve(filename), lines, StandardCharsets.UTF_8);
    }

    private static Map<String, String> canada() {
        Map<String, String> regions = new LinkedHashMap<>();
        regions.put("AB", "Alberta");
        regions.put("BC", "British Columbia");
        regions.put("MB", "Manitoba");
        regions.put("NB", "New Brunswick");
        regions.put("NL", "Newfoundland and Labrador");
        regions.put("NT", "Northwest Territories");
        regions.put("NS", "Nova Scotia");
        regions.put("NU", "Nunavut");
        regions.put("ON", "Ontario");
        regions.put("PE", "Prince Edward Island");
        regions.put("QC", "Québec");
        regions.put("SK", "Saskatchewan");
        regions.put("YT", "Yukon Territory");
        return regions;
    }
}
