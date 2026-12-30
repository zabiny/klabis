package com.klabis.events.application.sync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisWebUrls;
import com.dpolach.api.orisclient.dto.EventDetails;
import com.dpolach.api.orisclient.dto.EventDetailsBuilder;
import com.dpolach.api.orisclient.dto.Organizer;
import com.klabis.CleanupTestData;
import com.klabis.TestApplicationConfiguration;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.TagRepository;
import com.klabis.events.EventId;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.OrisEventImportPort;
import com.klabis.events.domain.Event;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.SyncRecord;
import com.klabis.sync.domain.SyncStatus;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.domain.SyncEntityType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Integration tests for {@link EventSynchronization} wired into the real
 * synchronisation engine against a stubbed ORIS client.
 */
@SpringBootTest
@ActiveProfiles({"test", "oris"})
@MockitoBean(types = {OrisApiClient.class, OrisWebUrls.class})
@Import(TestApplicationConfiguration.class)
@CleanupTestData
@DisplayName("EventSynchronization — wired into the synchronisation engine")
class EventSynchronizationIntegrationTest {

    @Autowired
    private EventManagementPort eventManagementPort;

    @Autowired
    private OrisEventImportPort orisEventImportPort;

    @Autowired
    private SynchronizationPort synchronizationPort;

    @Autowired
    private TaggingPort taggingPort;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private OrisApiClient orisApiClient;

    @Autowired
    private OrisWebUrls orisWebUrls;

    private static final java.util.concurrent.atomic.AtomicInteger ORIS_ID_SEQUENCE =
            new java.util.concurrent.atomic.AtomicInteger(555_000);

    private int orisId;
    private EventId eventId;
    private SyncRecord enrolled;

    @BeforeEach
    void setUp() {
        orisId = ORIS_ID_SEQUENCE.incrementAndGet();
        when(orisWebUrls.eventUrl(orisId)).thenReturn("https://oris.ceskyorientak.cz/Zavod?id=" + orisId);
        stubOrisEventDetails("Spring Sprint");

        Event imported = orisEventImportPort.importEventFromOris(orisId);
        eventId = imported.getId();

        // importEventFromOris already enrols the event with the engine —
        // look up that enrolment rather than enrolling a second time, which collides
        // on the sync_record unique constraint.
        enrolled = synchronizationPort.findByTarget(
                        new SyncTarget(SyncEntityType.EVENT, eventId.value().toString()))
                .orElseThrow();
    }

    @Test
    @DisplayName("an external change is written inward when nothing changed locally")
    void inwardWriteOnExternalChange() {
        synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");

        stubOrisEventDetails("Spring Sprint Renamed");
        SyncRecord afterPass = synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");

        assertThat(afterPass.getStatus()).isEqualTo(SyncStatus.IN_SYNC);
        Event updated = eventManagementPort.getEvent(eventId, true);
        assertThat(updated.getName()).isEqualTo("Spring Sprint Renamed");
    }

    @Test
    @DisplayName("externalVersion() never yields a token, so every pass performs a full external read")
    void everyPassFallsBackToFullRead() {
        synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");

        Mockito.clearInvocations(orisApiClient);
        synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");

        Mockito.verify(orisApiClient, Mockito.atLeastOnce()).getEventDetails(orisId);
    }

    @Test
    @DisplayName("synchronising an imported, tagged event keeps its tags")
    void synchronisationKeepsTags() {
        TagSource source = new TagSource("TRAINING_GROUP", java.util.UUID.randomUUID());
        TagId tagId = taggingPort.defineTag(source, "Dorost", java.util.Set.of(TaggableType.EVENT));
        try {
            TaggableRef ref = new TaggableRef(TaggableType.EVENT, eventId.value());
            tagRepository.replaceAttachments(ref, java.util.Set.of(tagId));

            synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");
            stubOrisEventDetails("Spring Sprint Renamed");
            synchronizationPort.synchronizeNow(enrolled.getId(), "test-user");

            assertThat(eventManagementPort.getEvent(eventId, true).getName()).isEqualTo("Spring Sprint Renamed");
            assertThat(taggingPort.tagsOf(ref)).containsExactly(new TagView(tagId, "Dorost"));
        } finally {
            taggingPort.removeTagOf(source);
        }
    }

    private void stubOrisEventDetails(String name) {
        EventDetails details = EventDetailsBuilder.builder()
                .name(name)
                .date(LocalDate.of(2026, 5, 1))
                .place("Brno Park")
                .org1(new Organizer(205, "OOB", "Orel Brno"))
                .build();

        when(orisApiClient.getEventDetails(orisId)).thenReturn(
                new OrisApiClient.OrisResponse<>(details, "JSON", "OK", null, "getEvent"));
    }
}
