package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisWebUrls;
import com.dpolach.api.orisclient.dto.EventClass;
import com.dpolach.api.orisclient.dto.EventDetails;
import com.dpolach.api.orisclient.dto.Level;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.EventNotFoundException;
import com.klabis.events.application.sync.OrisEventData;
import com.klabis.events.application.sync.OrisEventDataBuilder;
import com.klabis.events.application.sync.OrisEventSource;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Reads an ORIS event and translates its fields into {@link OrisEventData}; the Klabis decisions on that data
 * are made on the application side.
 * <p>
 * Deliberately NOT {@code @Transactional}: the synchronisation engine reads the external side with no
 * transaction open, and wrapping this would hold one around the blocking ORIS call.
 */
@OrisIntegrationComponent
@SecondaryAdapter
class OrisEventDetailsReader implements OrisEventSource {

    private final OrisApiClient orisApiClient;
    private final OrisWebUrls orisWebUrls;

    OrisEventDetailsReader(OrisApiClient orisApiClient, OrisWebUrls orisWebUrls) {
        this.orisApiClient = orisApiClient;
        this.orisWebUrls = orisWebUrls;
    }

    @Override
    public OrisEventData read(int orisId) {
        EventDetails details = orisApiClient.getEventDetails(orisId).payload()
                .orElseThrow(() -> new EventNotFoundException(orisId));
        return toData(details, orisId, orisWebUrls);
    }

    static OrisEventData toData(EventDetails details, int orisId, OrisWebUrls orisWebUrls) {
        Level level = details.level();
        return OrisEventDataBuilder.builder()
                .orisId(orisId)
                .name(details.name())
                .date(details.date())
                .place(details.place())
                .websiteUrl(orisWebUrls.eventUrl(orisId))
                .organizer1Abbreviation(details.org1() != null ? details.org1().abbreviation() : null)
                .organizer2Abbreviation(details.org2() != null ? details.org2().abbreviation() : null)
                .entryDate1(toLocalDate(details.entryDate1()))
                .entryDate2(toLocalDate(details.entryDate2()))
                .entryDate3(toLocalDate(details.entryDate3()))
                .disciplineId(details.discipline() != null ? details.discipline().id() : null)
                .levelId(level != null ? level.id() : null)
                .levelShortName(level != null ? level.shortName() : null)
                .levelName(level != null ? level.nameCZ() : null)
                .currency(details.currency())
                .classes(toClasses(details))
                .build();
    }

    private static LocalDate toLocalDate(ZonedDateTime dateTime) {
        return dateTime != null ? dateTime.toLocalDate() : null;
    }

    private static List<OrisEventData.EventClass> toClasses(EventDetails details) {
        if (details.classes() == null) {
            return List.of();
        }
        return details.classes().values().stream()
                .map((EventClass c) -> new OrisEventData.EventClass(c.id(), c.name(), c.fee()))
                .toList();
    }
}
