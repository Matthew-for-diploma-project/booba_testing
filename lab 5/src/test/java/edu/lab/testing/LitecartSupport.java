package edu.lab.testing;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.openqa.selenium.HasAuthentication;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.UsernameAndPassword;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

/** Настройки запуска и скриншоты по образцу lab3. */
final class LitecartSupport {
    private LitecartSupport() { }

    static URI adminBase() {
        String site = System.getProperty("siteUrl", "http://localhost:8080/litecart/");
        URI siteBase = URI.create(site.endsWith("/") ? site : site + "/");
        String configured = System.getProperty("adminUrl",
            System.getProperty("litecart.url", siteBase.resolve("admin/").toString()));
        URI admin = URI.create(configured.endsWith("/") ? configured : configured + "/");
        if (!("http".equals(admin.getScheme()) || "https".equals(admin.getScheme()))
                || admin.getHost() == null || admin.getRawUserInfo() != null
                || admin.getQuery() != null || admin.getFragment() != null) {
            throw new IllegalArgumentException("adminUrl must be an HTTP(S) directory URL without credentials or query.");
        }
        return admin;
    }

    static WebDriver newDriver() {
        int pause = Integer.parseInt(System.getProperty("pauseSeconds", "0"));
        if (pause < 0 || pause > 60) throw new IllegalArgumentException("pauseSeconds must be between 0 and 60");
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1280,900");
        if (Boolean.getBoolean("headless")) options.addArguments("--headless=new");
        String binary = System.getProperty("chromeBinary", System.getProperty("chrome.binary", ""));
        if (!binary.isBlank()) options.setBinary(binary);
        String version = System.getProperty("chrome.version", "");
        if (!version.isBlank()) options.setBrowserVersion(version);
        boolean basicAuth = Boolean.parseBoolean(System.getProperty("basicAuth",
            System.getProperty("basic.auth", "false")));
        URI admin = adminBase();
        String password = System.getenv("LITECART_ADMIN_PASSWORD");
        if (basicAuth && (password == null || password.isBlank())) {
            throw new IllegalStateException("Set LITECART_ADMIN_PASSWORD for HTTP Basic Auth.");
        }
        WebDriver driver = new ChromeDriver(options);
        try {
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            if (basicAuth) {
                ((HasAuthentication) driver).register(
                    uri -> admin.getHost().equals(uri.getHost())
                        && admin.getScheme().equals(uri.getScheme()) && admin.getPort() == uri.getPort(),
                    UsernameAndPassword.of(System.getProperty("admin.username", "admin"), password));
            }
            return driver;
        } catch (RuntimeException failure) {
            driver.quit();
            throw failure;
        }
    }

    static void saveScreenshot(WebDriver driver, String name) {
        if (driver == null) return;
        try {
            Path directory = Path.of("target", "screenshots");
            Files.createDirectories(directory);
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            Path file = directory.resolve(name + ".png");
            Files.write(file, png);
            System.out.println("Screenshot: " + file.toAbsolutePath());
        } catch (Exception failure) {
            System.err.println("Unable to save screenshot: " + failure.getClass().getSimpleName());
        }
    }

    static void checkpoint(WebDriver driver, String name) {
        saveScreenshot(driver, name);
        // Только пауза для показа преподавателю; ожидания элементов реализованы WebDriverWait.
        int seconds = Integer.parseInt(System.getProperty("pauseSeconds", "0"));
        if (seconds == 0) return;
        try {
            Thread.sleep(seconds * 1000L);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during inspection pause", failure);
        }
    }
}
