package com.klabis.sync.application;

import com.klabis.sync.domain.SyncProjectionFieldReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

@DisplayName("SyncProjectionFieldsService")
class SyncProjectionFieldsServiceTest {

    private final SyncProjectionFieldReader reader = mock(SyncProjectionFieldReader.class);
    private final SyncProjectionFieldsPort port = new SyncProjectionFieldsService(reader);

    @Test
    @DisplayName("rejects null projection")
    void rejectsNull() {
        assertThatThrownBy(() -> port.fields(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
