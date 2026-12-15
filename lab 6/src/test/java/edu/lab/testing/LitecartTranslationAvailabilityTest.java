package edu.lab.testing;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;

/** Неподдерживаемая функция должна быть пропущена; некорректный переключатель — провалить проверку. */
class LitecartTranslationAvailabilityTest {
    @Test void missingMasterReportsAnUnperformedCheck() {
        TestAbortedException result = assertThrows(TestAbortedException.class,
            () -> LitecartListsTest.requireTranslationMaster(0));
        assertTrue(result.getMessage().contains("Проверка массового выбора не выполнена"));
    }

    @Test void oneMasterAllowsTheCheckToContinue() {
        assertDoesNotThrow(() -> LitecartListsTest.requireTranslationMaster(1));
    }

    @Test void ambiguousMastersFailInsteadOfBeingSkipped() {
        assertThrows(AssertionFailedError.class,
            () -> LitecartListsTest.requireTranslationMaster(2));
    }
}
