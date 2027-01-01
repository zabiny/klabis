package com.klabis.calendar.application;

import com.klabis.calendar.CalendarItemId;
import com.klabis.calendar.CalendarItemTestDataBuilder;
import com.klabis.calendar.domain.*;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.application.EventScheduleQuery;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CalendarManagementService Unit Tests")
class CalendarManagementServiceTest {

    @Mock
    private CalendarRepository calendarRepository;

    @Mock
    private EventScheduleQuery eventScheduleQuery;

    @Mock
    private TaggingPort taggingPort;

    private CalendarManagementService testedSubject;

    @BeforeEach
    void setUp() {
        testedSubject = new CalendarManagementService(calendarRepository, eventScheduleQuery, taggingPort);
    }

    @Nested
    @DisplayName("listCalendarItems")
    class ListCalendarItemsTests {

        private final LocalDate startDate = LocalDate.of(2026, 6, 1);
        private final LocalDate endDate = LocalDate.of(2026, 6, 30);
        private final UserId viewer = new UserId(UUID.randomUUID());
        private final MemberId viewerMember = new MemberId(viewer.uuid());

        private CalendarItemsQueryBuilder query() {
            return CalendarItemsQueryBuilder.builder()
                    .startDate(startDate)
                    .endDate(endDate)
                    .sort(Sort.unsorted())
                    .viewer(viewer)
                    .viewerMember(viewerMember);
        }

        private CalendarItemsQueryBuilder onlyGroupsQuery() {
            return query().mySchedule(false).otherItems(false);
        }

        @Test
        @DisplayName("should default missing bounds to the current month")
        @FixedApplicationClock("2026-02-17T10:00:00Z")
        void shouldDefaultMissingBoundsToCurrentMonth() {
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(query().startDate(null).endDate(null).build());

            verify(calendarRepository).findByFilter(
                    eq(CalendarFilter.dateRange(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28))), any());
        }

        @Test
        @DisplayName("should query no section when all flags are false")
        void shouldQueryNoSectionWhenAllFlagsFalse() {
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());
            when(taggingPort.tagsFollowedBy(viewer)).thenReturn(Set.of());
            when(eventScheduleQuery.findEventIdsForMemberSchedule(viewerMember, startDate, endDate))
                    .thenReturn(Set.of());

            testedSubject.listCalendarItems(query().mySchedule(false).myGroups(false).otherItems(false).build());

            ArgumentCaptor<CalendarFilter> captor = ArgumentCaptor.forClass(CalendarFilter.class);
            verify(calendarRepository).findByFilter(captor.capture(), any());
            assertThat(captor.getValue().sections()).isEmpty();
        }

        @Test
        @DisplayName("should not let mySchedule=true narrow the other sections")
        void shouldNotNarrowWhenMyScheduleTrue() {
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(query().mySchedule(true).build());

            ArgumentCaptor<CalendarFilter> captor = ArgumentCaptor.forClass(CalendarFilter.class);
            verify(calendarRepository).findByFilter(captor.capture(), any());
            assertThat(captor.getValue().sections()).containsExactlyInAnyOrder(CalendarSection.values());
        }

        @Test
        @DisplayName("should return list of calendar items for given date range")
        void shouldReturnListOfCalendarItemsForDateRange() {
            ManualCalendarItem item1 = CalendarItemTestDataBuilder.aCalendarItem()
                    .withName("March Training")
                    .withStartDate(LocalDate.of(2026, 6, 10))
                    .withEndDate(LocalDate.of(2026, 6, 10))
                    .buildManual();
            ManualCalendarItem item2 = CalendarItemTestDataBuilder.aCalendarItem()
                    .withName("March Event")
                    .withStartDate(LocalDate.of(2026, 6, 20))
                    .withEndDate(LocalDate.of(2026, 6, 20))
                    .buildManual();
            when(calendarRepository.findByFilter(eq(CalendarFilter.dateRange(startDate, endDate)), any()))
                    .thenReturn(List.of(item1, item2));

            List<CalendarItem> result = testedSubject.listCalendarItems(query().build());

            assertThat(result).extracting(CalendarItem::getName).containsExactly("March Training", "March Event");
        }

        @Test
        @DisplayName("should skip resolution of the viewer's inputs when all sections are checked")
        void shouldSkipResolutionWhenAllSectionsChecked() {
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(query().build());

            verifyNoInteractions(eventScheduleQuery, taggingPort);
        }

        @Test
        @DisplayName("should accept date range of exactly 366 days")
        void shouldAcceptDateRangeOfExactly366Days() {
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            List<CalendarItem> result = testedSubject.listCalendarItems(
                    query().startDate(LocalDate.of(2024, 1, 1)).endDate(LocalDate.of(2024, 12, 31)).build());

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should throw exception when date range exceeds 366 days")
        void shouldThrowExceptionWhenDateRangeExceeds366Days() {
            CalendarItemsQuery tooLong = query()
                    .startDate(LocalDate.of(2024, 1, 1)).endDate(LocalDate.of(2025, 1, 2)).build();

            assertThatThrownBy(() -> testedSubject.listCalendarItems(tooLong))
                    .isInstanceOf(DateRangeTooLongException.class)
                    .hasMessageContaining("Date range must not exceed 366 days")
                    .hasMessageContaining("368");
        }

        @Test
        @DisplayName("should throw exception when date range exceeds 366 days in non-leap year")
        void shouldThrowExceptionWhenDateRangeExceeds366DaysInNonLeapYear() {
            CalendarItemsQuery tooLong = query()
                    .startDate(LocalDate.of(2025, 1, 1)).endDate(LocalDate.of(2026, 1, 2)).build();

            assertThatThrownBy(() -> testedSubject.listCalendarItems(tooLong))
                    .isInstanceOf(DateRangeTooLongException.class);
        }

        @Test
        @DisplayName("should pass the sort to the repository")
        void shouldPassSortToRepository() {
            Sort sort = Sort.by(Sort.Direction.DESC, "startDate");
            when(calendarRepository.findByFilter(any(), eq(sort))).thenReturn(List.of());

            testedSubject.listCalendarItems(query().sort(sort).build());

            verify(calendarRepository).findByFilter(any(), eq(sort));
        }

        @Test
        @DisplayName("should resolve schedule events of the viewer's member profile and the tagged objects of followed tags")
        void shouldResolveInputsWhenNotAllSectionsChecked() {
            EventId scheduled = new EventId(UUID.randomUUID());
            EventId taggedEvent = new EventId(UUID.randomUUID());
            CalendarItemId taggedItem = CalendarItemId.generate();
            TagId followed = TagId.generate();
            when(eventScheduleQuery.findEventIdsForMemberSchedule(viewerMember, startDate, endDate))
                    .thenReturn(Set.of(scheduled));
            when(taggingPort.tagsFollowedBy(viewer)).thenReturn(Set.of(followed));
            when(taggingPort.objectsTaggedWithAny(Set.of(followed), TaggableType.EVENT))
                    .thenReturn(Set.of(taggedEvent.value()));
            when(taggingPort.objectsTaggedWithAny(Set.of(followed), TaggableType.CALENDAR_ITEM))
                    .thenReturn(Set.of(taggedItem.value()));
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(onlyGroupsQuery().build());

            CalendarFilter expected = CalendarFilterBuilder.builder()
                    .startDate(startDate).endDate(endDate)
                    .sections(EnumSet.of(CalendarSection.MY_GROUPS))
                    .myScheduleEventIds(Set.of(scheduled))
                    .myGroupEventIds(Set.of(taggedEvent))
                    .myGroupItemIds(Set.of(taggedItem))
                    .build();
            verify(calendarRepository).findByFilter(eq(expected), any());
        }

        @Test
        @DisplayName("should resolve no schedule for a viewer without a member profile, still resolving the followed groups of a guardian")
        void shouldResolveOnlyGroupsForViewerWithoutMemberProfile() {
            EventId taggedEvent = new EventId(UUID.randomUUID());
            TagId followed = TagId.generate();
            when(taggingPort.tagsFollowedBy(viewer)).thenReturn(Set.of(followed));
            when(taggingPort.objectsTaggedWithAny(Set.of(followed), TaggableType.EVENT))
                    .thenReturn(Set.of(taggedEvent.value()));
            when(taggingPort.objectsTaggedWithAny(Set.of(followed), TaggableType.CALENDAR_ITEM)).thenReturn(Set.of());
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(
                    onlyGroupsQuery().viewerMember(null).build());

            verifyNoInteractions(eventScheduleQuery);
            ArgumentCaptor<CalendarFilter> captor = ArgumentCaptor.forClass(CalendarFilter.class);
            verify(calendarRepository).findByFilter(captor.capture(), any());
            assertThat(captor.getValue().myScheduleEventIds()).isEmpty();
            assertThat(captor.getValue().myGroupEventIds()).containsExactly(taggedEvent);
        }

        @Test
        @DisplayName("should not look up tagged objects when the viewer follows no tag")
        void shouldNotLookUpTaggedObjectsWithoutFollowedTags() {
            when(taggingPort.tagsFollowedBy(viewer)).thenReturn(Set.of());
            when(eventScheduleQuery.findEventIdsForMemberSchedule(viewerMember, startDate, endDate))
                    .thenReturn(Set.of());
            when(calendarRepository.findByFilter(any(), any())).thenReturn(List.of());

            testedSubject.listCalendarItems(query().mySchedule(false).myGroups(false).build());

            verify(taggingPort, never()).objectsTaggedWithAny(any(), any());
        }
    }

    @Nested
    @DisplayName("getCalendarItem")
    class GetCalendarItemTests {

        @Test
        @DisplayName("should return calendar item dto when item exists")
        void shouldReturnCalendarItemDtoWhenExists() {
            UUID calendarItemId = UUID.randomUUID();
            ManualCalendarItem calendarItem = CalendarItemTestDataBuilder.aCalendarItemWithId(new CalendarItemId(calendarItemId))
                    .withName("Test Event")
                    .withDescription("Test description")
                    .buildManual();

            when(calendarRepository.findById(any())).thenReturn(Optional.of(calendarItem));

            CalendarItem result = testedSubject.getCalendarItem(new CalendarItemId(calendarItemId));

            assertThat(result.getId().value()).isEqualTo(calendarItemId);
            assertThat(result.getName()).isEqualTo("Test Event");
            assertThat(result.getDescription()).isEqualTo("Test description");
        }

        @Test
        @DisplayName("should throw CalendarNotFoundException when item not found")
        void shouldThrowExceptionWhenNotFound() {
            UUID calendarItemId = UUID.randomUUID();

            when(calendarRepository.findById(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.getCalendarItem(new CalendarItemId(calendarItemId)))
                    .isInstanceOf(CalendarNotFoundException.class)
                    .hasMessageContaining(calendarItemId.toString());
        }
    }

    @Nested
    @DisplayName("createCalendarItem")
    class CreateCalendarItemTests {

        @Test
        @DisplayName("should create ManualCalendarItem and return it")
        void shouldCreateCalendarItemAndReturnIt() {
            CalendarItem.CreateCalendarItem command = CalendarItemCreateCalendarItemBuilder.builder()
                    .name("New Event")
                    .description("New event description")
                    .startDate(LocalDate.of(2026, 3, 15))
                    .endDate(LocalDate.of(2026, 3, 15))
                    .build();

            ManualCalendarItem savedItem = CalendarItemTestDataBuilder.aCalendarItem()
                    .withName("New Event")
                    .buildManual();

            when(calendarRepository.save(any(ManualCalendarItem.class))).thenReturn(savedItem);

            CalendarItem result = testedSubject.createCalendarItem(command);

            assertThat(result).isEqualTo(savedItem);
            ArgumentCaptor<ManualCalendarItem> created = ArgumentCaptor.forClass(ManualCalendarItem.class);
            verify(calendarRepository).save(created.capture());
            assertThat(created.getValue().getName()).isEqualTo("New Event");
            assertThat(created.getValue().getDescription()).isEqualTo("New event description");
            assertThat(created.getValue().getStartDate()).isEqualTo(LocalDate.of(2026, 3, 15));
            assertThat(created.getValue().getEndDate()).isEqualTo(LocalDate.of(2026, 3, 15));
        }
    }

    @Nested
    @DisplayName("updateCalendarItem")
    class UpdateCalendarItemTests {

        @Test
        @DisplayName("should update ManualCalendarItem")
        void shouldUpdateManualCalendarItem() {
            UUID calendarItemId = UUID.randomUUID();
            ManualCalendarItem existingItem = CalendarItemTestDataBuilder.aCalendarItem()
                    .withName("Old Name")
                    .buildManual();

            CalendarItem.UpdateCalendarItem command = CalendarItemUpdateCalendarItemBuilder.builder()
                    .name("Updated Name")
                    .description("Updated description")
                    .startDate(LocalDate.of(2026, 3, 20))
                    .endDate(LocalDate.of(2026, 3, 20))
                    .build();

            when(calendarRepository.findById(any())).thenReturn(Optional.of(existingItem));
            when(calendarRepository.save(any(ManualCalendarItem.class))).thenReturn(existingItem);

            testedSubject.updateCalendarItem(new CalendarItemId(calendarItemId), command);

            assertThat(existingItem.getName()).isEqualTo("Updated Name");
            assertThat(existingItem.getDescription()).isEqualTo("Updated description");
            verify(calendarRepository).save(existingItem);
        }

        @Test
        @DisplayName("should throw CalendarItemReadOnlyException when updating event-linked item")
        void shouldThrowExceptionWhenUpdatingEventLinkedItem() {
            UUID calendarItemId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            EventCalendarItem eventLinkedItem = CalendarItemTestDataBuilder.aCalendarItem()
                    .withEventId(eventId)
                    .buildEventLinked(eventId);

            CalendarItem.UpdateCalendarItem command = CalendarItemUpdateCalendarItemBuilder.builder()
                    .name("Updated Name")
                    .description("Updated description")
                    .startDate(LocalDate.of(2026, 3, 20))
                    .endDate(LocalDate.of(2026, 3, 20))
                    .build();

            when(calendarRepository.findById(any())).thenReturn(Optional.of(eventLinkedItem));

            assertThatThrownBy(() -> testedSubject.updateCalendarItem(new CalendarItemId(calendarItemId), command))
                    .isInstanceOf(CalendarItemReadOnlyException.class);
        }

        @Test
        @DisplayName("should throw CalendarNotFoundException when item not found")
        void shouldThrowExceptionWhenNotFound() {
            UUID calendarItemId = UUID.randomUUID();
            CalendarItem.UpdateCalendarItem command = CalendarItemUpdateCalendarItemBuilder.builder()
                    .name("Updated Name")
                    .description("Updated description")
                    .startDate(LocalDate.of(2026, 3, 20))
                    .endDate(LocalDate.of(2026, 3, 20))
                    .build();

            when(calendarRepository.findById(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.updateCalendarItem(new CalendarItemId(calendarItemId), command))
                    .isInstanceOf(CalendarNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("deleteCalendarItem")
    class DeleteCalendarItemTests {

        @Test
        @DisplayName("should delete ManualCalendarItem")
        void shouldDeleteManualCalendarItem() {
            UUID calendarItemId = UUID.randomUUID();
            ManualCalendarItem manualItem = CalendarItemTestDataBuilder.aCalendarItem()
                    .withName("To Delete")
                    .buildManual();

            when(calendarRepository.findById(any())).thenReturn(Optional.of(manualItem));

            testedSubject.deleteCalendarItem(manualItem.getId());

            verify(calendarRepository).delete(manualItem);
            verify(taggingPort).detachAll(new TaggableRef(TaggableType.CALENDAR_ITEM, manualItem.getId().value()));
        }

        @Test
        @DisplayName("should throw CalendarItemReadOnlyException when deleting event-linked item")
        void shouldThrowExceptionWhenDeletingEventLinkedItem() {
            UUID calendarItemId = UUID.randomUUID();
            UUID eventId = UUID.randomUUID();
            EventCalendarItem eventLinkedItem = CalendarItemTestDataBuilder.aCalendarItem()
                    .withEventId(eventId)
                    .buildEventLinked(eventId);

            when(calendarRepository.findById(any())).thenReturn(Optional.of(eventLinkedItem));

            assertThatThrownBy(() -> testedSubject.deleteCalendarItem(new CalendarItemId(calendarItemId)))
                    .isInstanceOf(CalendarItemReadOnlyException.class);
        }

        @Test
        @DisplayName("should throw CalendarNotFoundException when item not found")
        void shouldThrowExceptionWhenNotFound() {
            UUID calendarItemId = UUID.randomUUID();

            when(calendarRepository.findById(any())).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.deleteCalendarItem(new CalendarItemId(calendarItemId)))
                    .isInstanceOf(CalendarNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("tags")
    class TagTests {

        private final TagId tag = TagId.generate();

        @Test
        @DisplayName("changeItemTags tags a manual item as CALENDAR_ITEM")
        void shouldChangeTagsOfManualItem() {
            ManualCalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            when(calendarRepository.findById(manual.getId())).thenReturn(Optional.of(manual));

            testedSubject.changeItemTags(manual.getId(), Set.of(tag));

            verify(taggingPort).changeTags(new TaggableRef(TaggableType.CALENDAR_ITEM, manual.getId().value()), Set.of(tag));
        }

        @Test
        @DisplayName("changeItemTags refuses an event-linked item")
        void shouldRefuseEventLinkedItem() {
            UUID eventId = UUID.randomUUID();
            EventCalendarItem linked = CalendarItemTestDataBuilder.aCalendarItem().buildEventLinked(eventId);
            when(calendarRepository.findById(linked.getId())).thenReturn(Optional.of(linked));

            assertThatThrownBy(() -> testedSubject.changeItemTags(linked.getId(), Set.of(tag)))
                    .isInstanceOf(CalendarItemReadOnlyException.class);
            verifyNoInteractions(taggingPort);
        }

        @Test
        @DisplayName("changeItemTags fails for an unknown item")
        void shouldFailForUnknownItem() {
            CalendarItemId id = new CalendarItemId(UUID.randomUUID());
            when(calendarRepository.findById(id)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> testedSubject.changeItemTags(id, Set.of(tag)))
                    .isInstanceOf(CalendarNotFoundException.class);
        }

        @Test
        @DisplayName("assignedTagSelection delegates to the tagging port for the item")
        void shouldReturnAssignableAttachedTags() {
            ManualCalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            when(calendarRepository.findById(manual.getId())).thenReturn(Optional.of(manual));
            when(taggingPort.assignedSelection(new TaggableRef(TaggableType.CALENDAR_ITEM, manual.getId().value())))
                    .thenReturn(Set.of(tag));

            assertThat(testedSubject.assignedTagSelection(manual.getId())).containsExactly(tag);
        }

        @Test
        @DisplayName("tagsOfItems reads the tags of all items with one batch call, event items by their event")
        void shouldReadTagsWithOneBatchCall() {
            ManualCalendarItem manual = CalendarItemTestDataBuilder.aCalendarItem().buildManual();
            UUID eventId = UUID.randomUUID();
            EventCalendarItem eventDate = CalendarItemTestDataBuilder.aCalendarItem().buildEventLinked(eventId);
            EventCalendarItem deadline = CalendarItemTestDataBuilder.aCalendarItem().buildRegistrationDeadlineLinked(eventId);
            TaggableRef manualRef = new TaggableRef(TaggableType.CALENDAR_ITEM, manual.getId().value());
            TaggableRef eventRef = new TaggableRef(TaggableType.EVENT, eventId);
            TagView view = new TagView(tag, "Žáci");
            when(taggingPort.tagsOf(Set.of(manualRef, eventRef)))
                    .thenReturn(Map.of(manualRef, List.of(view), eventRef, List.of(view)));

            var result = testedSubject.tagsOfItems(List.of(manual, eventDate, deadline));

            assertThat(result).containsOnlyKeys(manual.getId(), eventDate.getId(), deadline.getId());
            assertThat(result.get(eventDate.getId())).containsExactly(view);
            assertThat(result.get(deadline.getId())).containsExactly(view);
            assertThat(result.get(manual.getId())).containsExactly(view);
            verify(taggingPort, org.mockito.Mockito.times(1)).tagsOf(any(Set.class));
        }
    }
}
