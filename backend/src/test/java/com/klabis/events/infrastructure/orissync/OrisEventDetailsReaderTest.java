package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisWebUrls;
import com.dpolach.api.orisclient.dto.Discipline;
import com.dpolach.api.orisclient.dto.EventClass;
import com.dpolach.api.orisclient.dto.EventDetails;
import com.dpolach.api.orisclient.dto.Level;
import com.dpolach.api.orisclient.dto.Organizer;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.sync.OrisEventData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisEventDetailsReader — translation of ORIS EventDetails")
class OrisEventDetailsReaderTest {

    private static final int ORIS_ID = 100;

    @Mock
    private OrisApiClient orisApiClient;

    @Mock
    private OrisWebUrls orisWebUrls;

    private OrisEventDetailsReader reader;

    @BeforeEach
    void setUp() {
        reader = new OrisEventDetailsReader(orisApiClient, orisWebUrls);
    }

    @Test
    @DisplayName("translates the ORIS fields one to one, without applying any Klabis decision")
    void translatesFields() {
        EventClass m21 = Mockito.mock(EventClass.class);
        when(m21.id()).thenReturn("100");
        when(m21.name()).thenReturn("M21");
        when(m21.fee()).thenReturn("250");
        EventClass blank = Mockito.mock(EventClass.class);
        when(blank.id()).thenReturn("101");
        when(blank.name()).thenReturn("");
        when(blank.fee()).thenReturn("n/a");
        Map<String, EventClass> classes = new LinkedHashMap<>();
        classes.put("100", m21);
        classes.put("101", blank);

        EventDetails details = Mockito.mock(EventDetails.class);
        when(details.name()).thenReturn("Sprint závod");
        when(details.date()).thenReturn(LocalDate.of(2026, 9, 1));
        when(details.place()).thenReturn("Brno");
        when(details.org1()).thenReturn(new Organizer(1, "", "Empty"));
        when(details.org2()).thenReturn(new Organizer(2, "PRG", "Prague"));
        when(details.entryDate1()).thenReturn(LocalDate.of(2026, 4, 1).atStartOfDay(ZoneId.of("Europe/Prague")));
        when(details.entryDate2()).thenReturn(null);
        when(details.entryDate3()).thenReturn(LocalDate.of(2026, 6, 1).atStartOfDay(ZoneId.of("Europe/Prague")));
        when(details.discipline()).thenReturn(new Discipline(3, "SP", "Sprint", "Sprint"));
        when(details.level()).thenReturn(new Level(3, "MČR", "Mistrovství ČR", "Czech Championships"));
        when(details.currency()).thenReturn("EUR");
        when(details.classes()).thenReturn(classes);
        when(orisApiClient.getEventDetails(ORIS_ID)).thenReturn(okResponse(details));
        when(orisWebUrls.eventUrl(ORIS_ID)).thenReturn("https://oris.example.cz/event/" + ORIS_ID);

        OrisEventData data = reader.read(ORIS_ID);

        assertThat(data.orisId()).isEqualTo(ORIS_ID);
        assertThat(data.name()).isEqualTo("Sprint závod");
        assertThat(data.date()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(data.place()).isEqualTo("Brno");
        assertThat(data.websiteUrl()).isEqualTo("https://oris.example.cz/event/" + ORIS_ID);
        assertThat(data.organizer1Abbreviation()).isEmpty();
        assertThat(data.organizer2Abbreviation()).isEqualTo("PRG");
        assertThat(data.entryDate1()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(data.entryDate2()).isNull();
        assertThat(data.entryDate3()).isEqualTo(LocalDate.of(2026, 6, 1));
        assertThat(data.disciplineId()).isEqualTo(3);
        assertThat(data.levelId()).isEqualTo(3);
        assertThat(data.levelShortName()).isEqualTo("MČR");
        assertThat(data.levelName()).isEqualTo("Mistrovství ČR");
        assertThat(data.currency()).isEqualTo("EUR");
        assertThat(data.classes()).containsExactly(
                new OrisEventData.EventClass("100", "M21", "250"),
                new OrisEventData.EventClass("101", "", "n/a"));
    }

    @Test
    @DisplayName("keeps absent ORIS parts absent")
    void keepsAbsentPartsAbsent() {
        EventDetails details = Mockito.mock(EventDetails.class);
        when(orisApiClient.getEventDetails(ORIS_ID)).thenReturn(okResponse(details));
        when(orisWebUrls.eventUrl(ORIS_ID)).thenReturn("https://oris.example.cz/event/" + ORIS_ID);

        OrisEventData data = reader.read(ORIS_ID);

        assertThat(data.organizer1Abbreviation()).isNull();
        assertThat(data.organizer2Abbreviation()).isNull();
        assertThat(data.disciplineId()).isNull();
        assertThat(data.levelId()).isNull();
        assertThat(data.classes()).isEmpty();
    }

    @Test
    @DisplayName("should throw EventNotFoundException when ORIS returns no data for the given ID")
    void shouldThrowEventNotFoundWhenOrisReturnsEmpty() {
        int orisId = 9999;

        when(orisApiClient.getEventDetails(orisId)).thenReturn(
                new OrisApiClient.OrisResponse<>(null, "JSON", "OK", null, "getEvent"));

        assertThatThrownBy(() -> reader.read(orisId))
                .isInstanceOf(EventNotFoundException.class);
    }

    private OrisApiClient.OrisResponse<EventDetails> okResponse(EventDetails details) {
        return new OrisApiClient.OrisResponse<>(details, "JSON", "OK", null, "getEvent");
    }
}
