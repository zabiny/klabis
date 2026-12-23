package com.klabis.membershipfees.application;

import com.klabis.common.ui.HalFormsInlineOption;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.domain.EventType;
import com.klabis.events.domain.EventTypeCreateEventTypeBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("MembershipFeeTypeOptionsService")
class MembershipFeeTypeOptionsServiceTest {

    private final EventTypeManagementPort eventTypeManagementPort = mock(EventTypeManagementPort.class);
    private final MembershipFeeTypeOptionsPort service =
            new MembershipFeeTypeOptionsService(mock(RankingOptionsPort.class), eventTypeManagementPort);

    @Test
    @DisplayName("should offer event types as id/name options in the order of the events module")
    void shouldOfferEventTypesInGivenOrder() {
        EventType training = eventType("Trénink", 0);
        EventType race = eventType("Závod", 1);
        EventType camp = eventType("Soustředění", 2);
        when(eventTypeManagementPort.listAllSorted()).thenReturn(List.of(training, race, camp));

        List<HalFormsInlineOption> options = service.listEventTypeOptions();

        assertThat(options).containsExactly(
                new HalFormsInlineOption(training.getId().value().toString(), "Trénink"),
                new HalFormsInlineOption(race.getId().value().toString(), "Závod"),
                new HalFormsInlineOption(camp.getId().value().toString(), "Soustředění"));
    }

    private static EventType eventType(String name, int sortOrder) {
        return EventType.create(EventTypeCreateEventTypeBuilder.builder().name(name).build(), sortOrder);
    }
}
