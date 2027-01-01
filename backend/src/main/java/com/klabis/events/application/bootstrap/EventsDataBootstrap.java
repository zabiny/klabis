package com.klabis.events.application.bootstrap;

import com.klabis.common.bootstrap.BootstrapDataInitializer;
import com.klabis.events.EventCategory;
import com.klabis.events.EventCategoryId;
import com.klabis.events.EventTypeId;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.domain.*;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

@Component
@Profile("example-data & !oris")
@Order(4)
class EventsDataBootstrap implements BootstrapDataInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(EventsDataBootstrap.class);

    private final EventRepository eventRepository;
    private final EventTypeManagementPort eventTypeManagement;
    private final Members members;
    private final Clock clock;

    EventsDataBootstrap(EventRepository eventRepository, EventTypeManagementPort eventTypeManagement, Members members,
                        Clock clock) {
        this.eventRepository = eventRepository;
        this.eventTypeManagement = eventTypeManagement;
        this.members = members;
        this.clock = clock;
    }

    @Override
    public boolean requiresBootstrap() {
        return eventRepository.findAll(EventFilter.all(), PageRequest.of(0, 1)).isEmpty();
    }

    @Override
    public void bootstrapData() {
        LocalDate today = LocalDate.now(clock);

        MemberId coordinator = members.findByRegistrationNumber("ZBM9000")
                .map(m -> new MemberId(m.memberId()))
                .orElse(null);
        MemberId regularMember = members.findByRegistrationNumber("ZBM9500")
                .map(m -> new MemberId(m.memberId()))
                .orElse(null);

        if (coordinator == null) {
            LOG.warn("Bootstrap coordinator (ZBM9000) not found — creating events without coordinator");
        }
        if (regularMember == null) {
            LOG.warn("Bootstrap member (ZBM9500) not found — skipping registrations");
        }

        List<EventType> allTypes = eventTypeManagement.listAllSorted();
        EventTypeId raceType = findTypeIdByName(allTypes, EventTypeDataBootstrap.RACE_TYPE_NAME);
        EventTypeId trainingType = findTypeIdByName(allTypes, EventTypeDataBootstrap.TRAINING_TYPE_NAME);

        if (raceType == null || trainingType == null) {
            LOG.warn("Bootstrap event types (Závod / Trénink) not found — events will be created without type");
        }

        createDraftEvents(today, coordinator, raceType, trainingType);
        createActiveEvents(today, coordinator, regularMember, raceType, trainingType);

        LOG.info("Created 5 DRAFT and 22 ACTIVE bootstrap events");
    }

    private void createDraftEvents(LocalDate today, MemberId coordinator, EventTypeId raceType, EventTypeId trainingType) {
        eventRepository.save(Event.create(new Event.CreateEvent(
                "Oblastní přebor – jarní kolo",
                today.plusDays(45),
                "Čeřínek",
                "OOB",
                null,
                asCoordinators(coordinator),
                raceType,
                RegistrationDeadlines.single(today.plusDays(38)),
                categoriesOf("M21", "W21", "M35", "W35", "M50", "W50")
        )));

        eventRepository.save(Event.create(new Event.CreateEvent(
                "Tréninkový závod na Vysočině",
                today.plusDays(60),
                "Žďár nad Sázavou",
                "OOB",
                null,
                null,
                trainingType,
                null,
                List.of()
        )));

        eventRepository.save(Event.create(new Event.CreateEvent(
                "Noční sprint v Jihlavě",
                today.plusDays(30),
                "Jihlava centrum",
                "OOB",
                "https://www.oob.cz/zavody/nocni-sprint",
                asCoordinators(coordinator),
                raceType,
                RegistrationDeadlines.single(today.plusDays(25)),
                categoriesOf("M21", "W21", "M40", "W40")
        )));

        eventRepository.save(Event.create(new Event.CreateEvent(
                "Přípravný závod – leso-test",
                today.plusDays(50),
                null,
                "OOB",
                null,
                null,
                trainingType,
                null,
                List.of()
        )));

        eventRepository.save(Event.create(new Event.CreateEvent(
                "Moravský pohár – 1. kolo",
                today.plusDays(55),
                "Třebíč",
                "OOB",
                null,
                asCoordinators(coordinator),
                raceType,
                RegistrationDeadlines.single(today.plusDays(48)),
                categoriesOf("M21", "W21", "M35", "W35", "M50", "W50", "M65")
        )));
    }

    private void createActiveEvents(LocalDate today, MemberId coordinator, MemberId regularMember, EventTypeId raceType, EventTypeId trainingType) {
        List<Event> activeEvents = List.of(
                publishedEvent(new Event.CreateEvent(
                        "Šárecký pohár",
                        today.minusDays(50),
                        "Praha – Šárecké údolí",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50001",
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(55)),
                        categoriesOf("M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Jarní pohár Vysočiny",
                        today.minusDays(40),
                        "Čeřínek",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(45)),
                        categoriesOf("M21", "W21", "M35", "W35")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Mistrovství ČR – sprint",
                        today.minusDays(30),
                        "Brno",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50002",
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(37)),
                        categoriesOf("M21", "W21", "M35", "W35", "M40", "W40")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Černavský sprint",
                        today.minusDays(20),
                        "Černava",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(25)),
                        List.of()
                )),
                publishedEvent(new Event.CreateEvent(
                        "Ligový závod – Vysočina",
                        today.minusDays(10),
                        null,
                        "OOB",
                        null,
                        null,
                        raceType,
                        null,
                        categoriesOf("M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Oblastní závod Jihomoravský kraj",
                        today.minusDays(5),
                        "Brno – Bystrc",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(10)),
                        categoriesOf("M21", "W21", "M35", "W35", "M50")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Žďárský pohár",
                        today.plusDays(5),
                        "Žďár nad Sázavou",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50003",
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(2)),
                        categoriesOf("M21", "W21", "M35", "W35")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Jihlavský noční sprint",
                        today.plusDays(12),
                        "Jihlava",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(8)),
                        List.of()
                )),
                publishedEvent(new Event.CreateEvent(
                        "Pohár OOB – 2. kolo",
                        today.plusDays(18),
                        "Třebíč",
                        "OOB",
                        null,
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(14)),
                        categoriesOf("M21", "W21", "M40", "W40", "M55")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Juniorský přebor Vysočiny",
                        today.plusDays(22),
                        "Čeřínek",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(18)),
                        categoriesOf("M18", "W18", "M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Krajský přebor – long",
                        today.plusDays(28),
                        null,
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50004",
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(22)),
                        categoriesOf("M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Přebor kraje Vysočina",
                        today.plusDays(35),
                        "Jihlava",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(28)),
                        categoriesOf("M21", "W21", "M35", "W35", "M50", "W50")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Celorepublikový pohár – 1. kolo",
                        today.plusDays(42),
                        "Šárka",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50005",
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(35)),
                        categoriesOf("M21", "W21", "M35", "W35", "M40", "W40", "M50")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Mistrovství ČR – middle",
                        today.plusDays(48),
                        "Brno – Soběšice",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(41)),
                        categoriesOf("M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Vysočina open",
                        today.plusDays(55),
                        "Čeřínek",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50006",
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(48)),
                        categoriesOf("M21", "W21", "M35", "W35", "M50", "W50")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Noční závod v Brně",
                        today.plusDays(62),
                        null,
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(55)),
                        List.of()
                )),
                publishedEvent(new Event.CreateEvent(
                        "Závod naděje – kategorie junioři",
                        today.plusDays(10),
                        "Třebíč",
                        "OOB",
                        null,
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(7)),
                        categoriesOf("M18", "W18")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Pohár Jihomoravského kraje – kolo 1",
                        today.minusDays(15),
                        "Brno – Komín",
                        "OOB",
                        null,
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(20)),
                        categoriesOf("M21", "W21", "M35")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Trénink – terén Černava",
                        today.plusDays(25),
                        "Černava",
                        "OOB",
                        null,
                        null,
                        trainingType,
                        null,
                        List.of()
                )),
                publishedEvent(new Event.CreateEvent(
                        "Ligový závod – Jihomoravský kraj",
                        today.plusDays(38),
                        "Brno",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50007",
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(31)),
                        categoriesOf("M21", "W21", "M35", "W35", "M40", "W40")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Vysočina cup – závěrečné kolo",
                        today.minusDays(3),
                        null,
                        "OOB",
                        null,
                        null,
                        raceType,
                        RegistrationDeadlines.single(today.minusDays(7)),
                        categoriesOf("M21", "W21")
                )),
                publishedEvent(new Event.CreateEvent(
                        "Ždárský pohár – finále sezóny",
                        today.plusDays(58),
                        "Žďár nad Sázavou",
                        "OOB",
                        "https://oris.ceskyorientak.cz/Zavod?id=50008",
                        asCoordinators(coordinator),
                        raceType,
                        RegistrationDeadlines.single(today.plusDays(50)),
                        categoriesOf("M21", "W21", "M35", "W35", "M50", "W50", "M65", "W65")
                ))
        );

        List<Event> savedEvents = new ArrayList<>();
        for (Event event : activeEvents) {
            savedEvents.add(eventRepository.save(event));
        }

        registerMembers(savedEvents, regularMember, coordinator);
    }

    private void registerMembers(List<Event> savedEvents, MemberId regularMember, MemberId adminMember) {
        LocalDate today = LocalDate.now(clock);

        List<Event> openEvents = savedEvents.stream()
                .filter(e -> e.getEventDate().isAfter(today) && e.areRegistrationsOpen())
                .collect(Collectors.toCollection(ArrayList::new));

        if (regularMember != null) {
            for (int i = 0; i < Math.min(5, openEvents.size()); i++) {
                Event event = openEvents.get(i);
                event.registerMember(regularMember, EventRegisterCommandBuilder.builder()
                        .siCardNumber("123456")
                        .categoryId(resolveFirstCategory(event))
                        .build());
                openEvents.set(i, eventRepository.save(event));
            }
        }

        if (adminMember != null) {
            for (int i = 0; i < Math.min(2, openEvents.size()); i++) {
                Event event = openEvents.get(i);
                if (event.findRegistration(adminMember).isEmpty()) {
                    event.registerMember(adminMember, EventRegisterCommandBuilder.builder()
                        .siCardNumber("999001")
                        .categoryId(resolveFirstCategory(event))
                        .build());
                    openEvents.set(i, eventRepository.save(event));
                }
            }
        }
    }

    private EventCategoryId resolveFirstCategory(Event event) {
        return event.getCategories().isEmpty() ? null : event.getCategories().get(0).id();
    }

    private static EventTypeId findTypeIdByName(List<EventType> types, String name) {
        return types.stream()
                .filter(t -> name.equalsIgnoreCase(t.getName()))
                .findFirst()
                .map(EventType::getId)
                .orElse(null);
    }

    private static Event publishedEvent(Event.CreateEvent command) {
        Event event = Event.create(command);
        event.publish();
        return event;
    }

    private static LinkedHashSet<MemberId> asCoordinators(MemberId coordinator) {
        LinkedHashSet<MemberId> set = new LinkedHashSet<>();
        if (coordinator != null) {
            set.add(coordinator);
        }
        return set;
    }

    private static List<EventCategory> categoriesOf(String... names) {
        return java.util.Arrays.stream(names).map(EventCategory::create).toList();
    }
}
