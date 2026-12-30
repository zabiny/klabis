# B01: events: domain

Line numbers are those of the reviewed version and may drift; the method name decides.

All paths below are relative to `backend/src/test/java/com/klabis/events/domain/` unless they start with `backend/`.
All 25 files are plain JUnit (no mocks, no Spring), so ordering is by number of methods affected, not runtime.
Production root: `backend/src/main/java/com/klabis/events/`.

## B01-C1

- **test:** backend/src/test/java/com/klabis/events/domain/* - EventStatusTest.java#shouldAllow* (5, from :18) and #shouldReject* (8, from :85) - EventTest.java#shouldFailWhenNameIsNull:137, #shouldFailWhenNameIsBlank:150, #shouldFailWhenEventDateIsNull:163, #shouldFailWhenOrganizerIsNull:202, #shouldFailWhenOrganizerIsBlank:215 - EventTest.java#shouldFailToUpdateWithNullName:524, #shouldFailToUpdateWithBlankName:535, #shouldFailToUpdateWithNullEventDate:546, #shouldFailToUpdateWithNullOrganizer:568, #shouldFailToUpdateWithBlankOrganizer:579 - EventTest.java#shouldFailToRegisterMemberWhenEventIsDraft:1594, #...IsFinished:1608, #...IsCancelled:1624 - SiCardNumberTest.java: InvalidCharacters (3), InvalidLength (4), NullAndBlankRejection (3) - WebsiteUrlTest.java: ValidUrls (7), InvalidSchemes (4), InvalidFormat (3), NullAndBlankRejection (3) - TransportModeTest.java (4) - RegistrationDeadlinesTest.java: LastMethod (4), NextRelevantMethod (6), RegistrationsOpenMethod (7) - DisciplineTest.java#shouldThrowWhenCodeIsBlank/CodeIsNull/NameIsBlank/NameIsNull
- **asserts:** One rule per group, evaluated for a table of inputs.
- **problem:** Matrices written as separate test methods.
- **target:** the same files
- **action:** rewrite (one @ParameterizedTest per group; keep every current input as a row, including the expected message/exception per row)
- **why:** criteria.md B and testing-guide "Matrices are one parameterized test".

## B01-C4

- **test:** - EventTest.java#updateRefusedOnEndedEvents:657 - EventTest.java#updateRefusedForFinished:737 - EventTest.java#updateRejectedOnFinishedEvent:845, #updateRejectedOnCancelledEvent:859 - EventAccommodationTest.java#notChangedWhenFinished:189, #notChangedWhenCancelled:199 - EventTransportTest.java#refusedOnFinished:157 and :385, #refusedOnCancelled:169 and :397
- **asserts:** `Event.update` is refused on a FINISHED or CANCELLED event.
- **problem:** The same status guard is re-tested once per updated field (10 extra methods).
- **target:** EventTest.java#shouldFailToUpdateEventInFinishedStatus:487 and #shouldFailToUpdateEventInCancelledStatus:506
- **action:** remove (duplicate of the two target tests; first strengthen them with `isInstanceOf(EventNotUpdatableException.class)` and one "state unchanged" assertion)
- **why:** Event.java:725-730 throws on status alone, before any field is read or assigned, so which field the command changes cannot affect the outcome.

## B01-C5

- **test:** EventTest.java#shouldDeduplicateCoordinatorsOnCreate:2816, #shouldDeduplicateCoordinatorsOnUpdate:2834
- **asserts:** Duplicate coordinator ids are stored once.
- **problem:** Cannot fail for the stated reason - the test itself builds a `LinkedHashSet` from two equal ids, so the command already holds one element before production code runs.
- **target:** -
- **action:** remove (no replacement: the behaviour is the JDK Set type of the command component; insertion order stays covered by #shouldStoreCoordinatorsInInsertionOrder and #updateShouldReplaceCoordinators)
- **why:** `CreateEvent`/`UpdateEvent` take `LinkedHashSet<MemberId>` (Event.java:107, :147); the aggregate only copies it (Event.java:745).

## B01-C6

- **test:** EventTest.java#editRegistrationRefusedAfterDeadline:1341, #editRegistrationRefusedOnEventDate:1366
- **asserts:** editRegistration is refused after the deadline, and on the event date.
- **problem:** Duplicates within the same class with identical setup (ACTIVE; date +10 with deadline yesterday, resp. date today without deadline) and identical message assertion.
- **target:** EventTest.java#shouldThrowWhenDeadlinePassed:2409, #shouldThrowWhenEditingOnEventDate:2434
- **action:** remove (duplicate of those two)
- **why:** The window check `assertRegistrationsOpen` runs before the command is read (Event.java editRegistration), so the extra transport/accommodation value in the command changes nothing.

## B01-C7

- **test:** SiCardNumberTest.java#shouldAccept4DigitNumber:31, #shouldAccept6DigitNumber:44, #shouldAccept8DigitNumber:57
- **asserts:** 4, 6 and 8 digit numbers are accepted.
- **problem:** Exact duplicates of the parameterized rows.
- **target:** SiCardNumberTest.java#shouldAcceptValid4To8DigitNumbers:21 (rows "1234", "123456", "12345678")
- **action:** remove (duplicate of #shouldAcceptValid4To8DigitNumbers)
- **why:** Same input, same factory, same assertion.

## B01-C8

- **test:** SiCardNumberTest.java#shouldBeEqualWhenNumbersAreSame:174, #shouldNotBeEqualWhenNumbersAreDifferent:187; WebsiteUrlTest.java#shouldBeEqualWhenUrlsAreSame:180, #shouldNotBeEqualWhenUrlsAreDifferent:193; CapacityTest.java#unlimitedIsExplicit:14, #limitedHoldsPlacesAndSubstitutes:20
- **asserts:** Record equality of value objects.
- **problem:** Tests compiler-generated equals/hashCode.
- **target:** -
- **action:** remove (no replacement: record equals/hashCode is generated by the compiler; none of these records hand-writes equals)
- **why:** `SiCardNumber`, `WebsiteUrl`, `Capacity.Limited/Unlimited` are records; testing-guide "No tests of record equals/hashCode".

## B01-C9

- **test:** EventStatusTest.java#shouldHaveDraftStatus:211, #shouldHaveActiveStatus, #shouldHaveCancelledStatus, #shouldHaveFinishedStatus (nested StatusProperties)
- **asserts:** An enum constant is not null and its name() equals its own identifier.
- **problem:** Cannot fail.
- **target:** -
- **action:** remove (no replacement: compiler-guaranteed)
- **why:** `domain/EventStatus.java` - plain enum constants.

## B01-C10

- **test:** EventCarpoolTest.java#carpoolErrorsAreBusinessRules:437; EventCarSeatingTest.java#errorsAreBusinessRules:256
- **asserts:** A domain exception is a subtype of BusinessRuleViolationException.
- **problem:** Asserts the declared class hierarchy, no behaviour.
- **target:** -
- **action:** remove (no replacement: type declaration; the refusals themselves are asserted by error type in the same files)
- **why:** `CarpoolNotAllowedException` / `CarSeatingNotAllowedException` class declarations.

## B01-C11

- **test:** EventTest.java#createFromOrisShouldInitializeEmptyCoordinators:2906, #shouldStoreEmptyCoordinatorsWhenNoneProvided:2803
- **asserts:** createFromOris / create without coordinators yield an empty collection.
- **problem:** Duplicates within the class.
- **target:** EventTest.java#shouldNotSetEventCoordinatorId:2187, #shouldCreateEventWithNullOptionalFields:109
- **action:** remove (duplicate of those two)
- **why:** Same factory, no coordinators, same `getCoordinators()).isEmpty()`.

## B01-C12

- **test:** EventTest.java#shouldAccumulateMultipleDomainEvents:2144
- **asserts:** After publish() there is one EventPublishedEvent.
- **problem:** Does not test accumulation (only one event is ever registered); passes for the wrong reason.
- **target:** EventTest.java#shouldRegisterEventPublishedEventWhenPublished:2045
- **action:** remove (duplicate of #shouldRegisterEventPublishedEventWhenPublished)
- **why:** create() registers no event (#shouldNotRegisterDomainEventWhenCreated:2037), so both tests assert the same list.

## B01-C13

- **test:** EventTest.java#shouldRegisterSanctionedMember:3277
- **asserts:** ORIS sync registers a member (one registration exists).
- **problem:** Name claims a member blocked from registering, but the test sets up no block (the aggregate has no such concept); passes for the wrong reason.
- **target:** EventTest.java#shouldCreateRegistrationFromOrisValues:3213
- **action:** remove (duplicate of #shouldCreateRegistrationFromOrisValues)
- **why:** `Event.syncRegistrationFromOris` receives only memberId and ORIS values; nothing distinguishes a sanctioned member.

## B01-C14

- **test:** EventFilterTest.java#nullMeansAllStatuses:33
- **asserts:** EventFilter.all() contains all statuses.
- **problem:** Identical body assertion to #noneAllowsAllStatuses:27 (the name promises the canonical constructor, the test calls all()).
- **target:** EventFilterTest.java#noneAllowsAllStatuses:27
- **action:** remove (duplicate of #noneAllowsAllStatuses; `all()` already passes null statuses to the canonical constructor)
- **why:** EventFilter.all() is `new EventFilter(null, ...)`.

## B01-C15

- **test:** EventTest.java#shouldClearRankingAndFeeWhenAbsentInUpdate:2633
- **asserts:** update() without ranking/fee leaves them null.
- **problem:** Cannot fail for the stated reason - the event is created without ranking and baseEntryFee, so both are null before update() runs.
- **target:** same method
- **action:** rewrite (create the event with RANKING and FEE, then update with null)
- **why:** `Event.update` assigns `this.ranking = command.ranking()` (Event.java:~749); the current test also passes if update ignores null.
