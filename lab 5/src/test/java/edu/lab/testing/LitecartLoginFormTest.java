package edu.lab.testing;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import static org.junit.jupiter.api.Assertions.*;

/** Предварительная проверка формы. Пароль не вводится, форма не отправляется. */
class LitecartLoginFormTest {
    @Test @DisplayName("S01: локаторы, ввод и очистка, переключение Remember Me")
    void loginFormElements() {
        WebDriver driver = LitecartSupport.newDriver();
        try {
            driver.get(LitecartSupport.adminBase().toString());
            new WebDriverWait(driver, Duration.ofSeconds(30)).until(
                ExpectedConditions.visibilityOfElementLocated(By.cssSelector("form[name='login_form']")));
            WebElement username = driver.findElement(By.name("username"));
            username.clear();
            username.sendKeys("lab5_probe");
            assertEquals("lab5_probe", username.getAttribute("value"));
            username.clear();
            assertEquals("", username.getAttribute("value"));
            assertEquals("password", driver.findElement(By.name("password")).getAttribute("type"));
            WebElement remember = driver.findElement(By.name("remember_me"));
            boolean initial = remember.isSelected();
            remember.click();
            assertEquals(!initial, remember.isSelected());
            remember.click();
            assertEquals(initial, remember.isSelected());
            assertFalse(driver.findElement(By.name("login")).getText().isBlank());
            LitecartSupport.checkpoint(driver, "login-form");
        } catch (RuntimeException | AssertionError failure) {
            LitecartSupport.saveScreenshot(driver, "login-form-failure");
            throw failure;
        } finally {
            driver.quit();
        }
    }
}
