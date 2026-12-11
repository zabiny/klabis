package com.klabis.common.settings;

import com.klabis.CleanupTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@DisplayName("ORIS club key settings")
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcSystemSettingsAdapter.class)
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = "DELETE FROM common.system_setting")
class OrisClubKeySettingsTest {

    @Autowired
    private SystemSettings systemSettings;

    private OrisClubKeySettings newInstance() {
        return new OrisClubKeySettings(systemSettings);
    }

    @Test
    @DisplayName("isSet() is false before any key is stored")
    void isSetFalseInitially() {
        assertThat(newInstance().isSet()).isFalse();
    }

    @Test
    @DisplayName("isSet() is true after store(...) and currentKey() returns the stored key")
    void storeMakesKeyAvailable() {
        OrisClubKeySettings settings = newInstance();

        settings.store("some-club-key");

        assertThat(settings.isSet()).isTrue();
        assertThat(settings.currentKey()).isEqualTo("some-club-key");
    }

    @Test
    @DisplayName("a key stored by one instance is held by a newly created one")
    void keySurvivesNewInstance() {
        newInstance().store("some-club-key");

        OrisClubKeySettings other = newInstance();

        assertThat(other.isSet()).isTrue();
        assertThat(other.currentKey()).isEqualTo("some-club-key");
    }

    @Test
    @DisplayName("clear() removes the key and it stays removed for a newly created instance")
    void clearRemovesKey() {
        OrisClubKeySettings settings = newInstance();
        settings.store("some-club-key");

        settings.clear();

        assertThat(settings.isSet()).isFalse();
        assertThat(newInstance().isSet()).isFalse();
    }

    @Test
    @DisplayName("blank key is refused and leaves a previously held key in force")
    void blankKeyIsRefused() {
        OrisClubKeySettings settings = newInstance();
        settings.store("original-key");

        assertThatIllegalArgumentException().isThrownBy(() -> settings.store(""));
        assertThatIllegalArgumentException().isThrownBy(() -> settings.store("   "));

        assertThat(settings.currentKey()).isEqualTo("original-key");
    }

    @Test
    @DisplayName("the port interface exposes no way to read the stored value back")
    void portExposesNoGetter() {
        Method[] methods = OrisClubKeyPort.class.getDeclaredMethods();

        assertThat(methods).extracting(Method::getName)
                .containsExactlyInAnyOrder("store", "isSet", "clear");
        assertThat(methods).allSatisfy(method -> assertThat(method.getReturnType())
                .as("method %s must not return a value that could disclose the stored key", method.getName())
                .isIn(void.class, boolean.class));
    }
}
