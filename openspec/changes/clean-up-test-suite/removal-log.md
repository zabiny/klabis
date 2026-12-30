# Removal log

## Baseline

Measured on commit `bc882263514376352899112e59cc4c59dff612a5`, before any test change.

| Suite | Test files | Test methods in source | Executed tests | Result |
|---|---:|---:|---:|---|
| Backend (`backend/src/test/java`) | 569 files with tests (631 Java files) in 1482 test classes incl. nested | 6041 (5831 `@Test`, 210 `@ParameterizedTest`) | 6749 | 6736 passed, 13 skipped, 0 failed |
| Frontend (`frontend/src`) | 244 | - | 3930 | 3930 passed |

The backend test runner reports the run as "6749/6749 passed"; the 13 skipped tests are visible only in the JUnit XML:
`MonitoringEndpointsTests` (3), `OidcFlowCrossModuleTest` (1), `OidcUserInfoEndpointTest` (6), `ModularEventsTest$EventRetryFlowTests` (1), `TokenHashTest$SecurityTimingAttackPrevention` (2).

Not counted: Playwright E2E scenarios and the tests of `tools/openapi-bundle`.

## Removed tests

| Removed test method | Finding id | Replacement test or "none: <reason>" |
|---|---|---|
| DisciplineTest#shouldThrowWhenCodeIsBlank | B01-C1 | DisciplineTest#shouldThrowWhenCodeOrNameIsMissing (row) |
| DisciplineTest#shouldThrowWhenCodeIsNull | B01-C1 | DisciplineTest#shouldThrowWhenCodeOrNameIsMissing (row) |
| DisciplineTest#shouldThrowWhenNameIsBlank | B01-C1 | DisciplineTest#shouldThrowWhenCodeOrNameIsMissing (row) |
| DisciplineTest#shouldThrowWhenNameIsNull | B01-C1 | DisciplineTest#shouldThrowWhenCodeOrNameIsMissing (row) |
| EventStatusTest#shouldAllowTransitionFromDraftToActive | B01-C1 | EventStatusTest#shouldAllowTransition (row) |
| EventStatusTest#shouldAllowTransitionFromDraftToCancelled | B01-C1 | EventStatusTest#shouldAllowTransition (row) |
| EventStatusTest#shouldAllowTransitionFromActiveToCancelled | B01-C1 | EventStatusTest#shouldAllowTransition (row) |
| EventStatusTest#shouldAllowTransitionFromActiveToFinished | B01-C1 | EventStatusTest#shouldAllowTransition (row) |
| EventStatusTest#shouldAllowStayingInSameStatus | B01-C1 | EventStatusTest#shouldAllowTransition (row) |
| EventStatusTest#shouldRejectTransitionFromFinishedToActive | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromFinishedToDraft | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromCancelledToActive | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromCancelledToDraft | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromActiveToDraft | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromCancelledToFinished | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromFinishedToCancelled | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventStatusTest#shouldRejectTransitionFromDraftToFinished | B01-C1 | EventStatusTest#shouldRejectTransition (row) |
| EventTest#shouldFailWhenNameIsNull | B01-C1 | EventTest#shouldFailWhenMandatoryFieldIsMissing (row) |
| EventTest#shouldFailWhenNameIsBlank | B01-C1 | EventTest#shouldFailWhenMandatoryFieldIsMissing (row) |
| EventTest#shouldFailWhenEventDateIsNull | B01-C1 | EventTest#shouldFailWhenMandatoryFieldIsMissing (row) |
| EventTest#shouldFailWhenOrganizerIsNull | B01-C1 | EventTest#shouldFailWhenMandatoryFieldIsMissing (row) |
| EventTest#shouldFailWhenOrganizerIsBlank | B01-C1 | EventTest#shouldFailWhenMandatoryFieldIsMissing (row) |
| EventTest#shouldFailToUpdateWithNullName | B01-C1 | EventTest#shouldFailToUpdateWithMissingMandatoryField (row) |
| EventTest#shouldFailToUpdateWithBlankName | B01-C1 | EventTest#shouldFailToUpdateWithMissingMandatoryField (row) |
| EventTest#shouldFailToUpdateWithNullEventDate | B01-C1 | EventTest#shouldFailToUpdateWithMissingMandatoryField (row) |
| EventTest#shouldFailToUpdateWithNullOrganizer | B01-C1 | EventTest#shouldFailToUpdateWithMissingMandatoryField (row) |
| EventTest#shouldFailToUpdateWithBlankOrganizer | B01-C1 | EventTest#shouldFailToUpdateWithMissingMandatoryField (row) |
| EventTest#shouldFailToRegisterMemberWhenEventIsDraft | B01-C1 | EventTest#shouldFailToRegisterMemberWhenEventIsNotActive (row) |
| EventTest#shouldFailToRegisterMemberWhenEventIsFinished | B01-C1 | EventTest#shouldFailToRegisterMemberWhenEventIsNotActive (row) |
| EventTest#shouldFailToRegisterMemberWhenEventIsCancelled | B01-C1 | EventTest#shouldFailToRegisterMemberWhenEventIsNotActive (row) |
| RegistrationDeadlinesTest#emptyReturnsEmpty | B01-C1 | RegistrationDeadlinesTest#returnsLastDeadline (row) |
| RegistrationDeadlinesTest#singleReturnsD1 | B01-C1 | RegistrationDeadlinesTest#returnsLastDeadline (row) |
| RegistrationDeadlinesTest#twoReturnsD2 | B01-C1 | RegistrationDeadlinesTest#returnsLastDeadline (row) |
| RegistrationDeadlinesTest#threeReturnsD3 | B01-C1 | RegistrationDeadlinesTest#returnsLastDeadline (row) |
| RegistrationDeadlinesTest#emptyAlwaysEmpty | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#singleFutureDeadline | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#singlePastDeadlineFallback | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#d1PassedD2Future | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#d1AndD2PassedD3Future | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#allPassedReturnsLast | B01-C1 | RegistrationDeadlinesTest#returnsNextRelevantDeadline (row) |
| RegistrationDeadlinesTest#emptyAlwaysOpen | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#singleFutureOpen | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#singleDeadlineOnTodayStillOpen | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#singlePastClosed | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#threeDeadlinesOpenBeforeLast | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#threeDeadlinesOpenOnLast | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| RegistrationDeadlinesTest#threeDeadlinesD1PassedStillOpen | B01-C1 | RegistrationDeadlinesTest#reportsWhetherRegistrationsAreOpen (row) |
| SiCardNumberTest#shouldRejectNumberWithLetters | B01-C1 | SiCardNumberTest#shouldRejectNonDigits (row) |
| SiCardNumberTest#shouldRejectNumberWithSpecialCharacters | B01-C1 | SiCardNumberTest#shouldRejectNonDigits (row) |
| SiCardNumberTest#shouldRejectNumberWithSpaces | B01-C1 | SiCardNumberTest#shouldRejectNonDigits (row) |
| SiCardNumberTest#shouldRejectTooShortNumber | B01-C1 | SiCardNumberTest#shouldRejectWrongLength (row) |
| SiCardNumberTest#shouldRejectTooLongNumber | B01-C1 | SiCardNumberTest#shouldRejectWrongLength (row) |
| SiCardNumberTest#shouldReject1DigitNumber | B01-C1 | SiCardNumberTest#shouldRejectWrongLength (row) |
| SiCardNumberTest#shouldReject10DigitNumber | B01-C1 | SiCardNumberTest#shouldRejectWrongLength (row) |
| SiCardNumberTest#shouldRejectNull | B01-C1 | SiCardNumberTest#shouldRejectMissingNumber (row) |
| SiCardNumberTest#shouldRejectBlankString | B01-C1 | SiCardNumberTest#shouldRejectMissingNumber (row) |
| SiCardNumberTest#shouldRejectEmptyString | B01-C1 | SiCardNumberTest#shouldRejectMissingNumber (row) |
| TransportModeTest#noneOffersNothing | B01-C1 | TransportModeTest#offersBusAndCars (row) |
| TransportModeTest#clubBusOffersBus | B01-C1 | TransportModeTest#offersBusAndCars (row) |
| TransportModeTest#carpoolAllowsCarsOnly | B01-C1 | TransportModeTest#offersBusAndCars (row) |
| TransportModeTest#combinedOffersBusAndCars | B01-C1 | TransportModeTest#offersBusAndCars (row) |
| WebsiteUrlTest#shouldAcceptValidHttpUrl | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptValidHttpsUrl | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptUrlWithPath | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptUrlWithQueryParameters | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptUrlWithPort | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptUrlWithSubdomain | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldAcceptUrlWithFragment | B01-C1 | WebsiteUrlTest#shouldAcceptValidUrl (row) |
| WebsiteUrlTest#shouldRejectFtpUrl | B01-C1 | WebsiteUrlTest#shouldRejectWrongScheme (row) |
| WebsiteUrlTest#shouldRejectFileUrl | B01-C1 | WebsiteUrlTest#shouldRejectWrongScheme (row) |
| WebsiteUrlTest#shouldRejectMailtoUrl | B01-C1 | WebsiteUrlTest#shouldRejectWrongScheme (row) |
| WebsiteUrlTest#shouldRejectUrlWithoutProtocol | B01-C1 | WebsiteUrlTest#shouldRejectWrongScheme (row) |
| WebsiteUrlTest#shouldRejectMalformedUrl | B01-C1 | WebsiteUrlTest#shouldRejectMalformed (row) |
| WebsiteUrlTest#shouldRejectUrlWithSpaces | B01-C1 | WebsiteUrlTest#shouldRejectMalformed (row) |
| WebsiteUrlTest#shouldRejectInvalidCharactersInUrl | B01-C1 | WebsiteUrlTest#shouldRejectMalformed (row) |
| WebsiteUrlTest#shouldRejectNull | B01-C1 | WebsiteUrlTest#shouldRejectMissingUrl (row) |
| WebsiteUrlTest#shouldRejectBlankString | B01-C1 | WebsiteUrlTest#shouldRejectMissingUrl (row) |
| WebsiteUrlTest#shouldRejectEmptyString | B01-C1 | WebsiteUrlTest#shouldRejectMissingUrl (row) |
| EventAccommodationTest#notChangedWhenFinished | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventAccommodationTest#notChangedWhenCancelled | B01-C4 | EventTest#shouldFailToUpdateEventInCancelledStatus |
| EventTest#updateRefusedOnEndedEvents | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus, #shouldFailToUpdateEventInCancelledStatus |
| EventTest#updateRefusedForFinished | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventTest#updateRejectedOnFinishedEvent | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventTest#updateRejectedOnCancelledEvent | B01-C4 | EventTest#shouldFailToUpdateEventInCancelledStatus |
| EventTransportTest#refusedOnFinished (offer mode) | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventTransportTest#refusedOnFinished (bus capacity) | B01-C4 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventTransportTest#refusedOnCancelled (offer mode) | B01-C4 | EventTest#shouldFailToUpdateEventInCancelledStatus |
| EventTransportTest#refusedOnCancelled (bus capacity) | B01-C4 | EventTest#shouldFailToUpdateEventInCancelledStatus |
| EventTest#shouldDeduplicateCoordinatorsOnCreate | B01-C5 | none: JDK Set type of the command component |
| EventTest#shouldDeduplicateCoordinatorsOnUpdate | B01-C5 | none: JDK Set type of the command component |
| EventTest#editRegistrationRefusedAfterDeadline | B01-C6 | EventTest#shouldThrowWhenDeadlinePassed |
| EventTest#editRegistrationRefusedOnEventDate | B01-C6 | EventTest#shouldThrowWhenEditingOnEventDate |
| SiCardNumberTest#shouldAccept4DigitNumber | B01-C7 | SiCardNumberTest#shouldAcceptValid4To8DigitNumbers ("1234") |
| SiCardNumberTest#shouldAccept6DigitNumber | B01-C7 | SiCardNumberTest#shouldAcceptValid4To8DigitNumbers ("123456") |
| SiCardNumberTest#shouldAccept8DigitNumber | B01-C7 | SiCardNumberTest#shouldAcceptValid4To8DigitNumbers ("12345678") |
| CapacityTest#unlimitedIsExplicit | B01-C8 | none: compiler-generated record equality |
| CapacityTest#limitedHoldsPlacesAndSubstitutes | B01-C8 | none: compiler-generated record equality |
| SiCardNumberTest#shouldBeEqualWhenNumbersAreSame | B01-C8 | none: compiler-generated record equality |
| SiCardNumberTest#shouldNotBeEqualWhenNumbersAreDifferent | B01-C8 | none: compiler-generated record equality |
| WebsiteUrlTest#shouldBeEqualWhenUrlsAreSame | B01-C8 | none: compiler-generated record equality |
| WebsiteUrlTest#shouldNotBeEqualWhenUrlsAreDifferent | B01-C8 | none: compiler-generated record equality |
| EventStatusTest#shouldHaveDraftStatus | B01-C9 | none: compiler-guaranteed enum constant |
| EventStatusTest#shouldHaveActiveStatus | B01-C9 | none: compiler-guaranteed enum constant |
| EventStatusTest#shouldHaveCancelledStatus | B01-C9 | none: compiler-guaranteed enum constant |
| EventStatusTest#shouldHaveFinishedStatus | B01-C9 | none: compiler-guaranteed enum constant |
| EventCarSeatingTest#errorsAreBusinessRules | B01-C10 | none: type declaration |
| EventCarpoolTest#carpoolErrorsAreBusinessRules | B01-C10 | none: type declaration |
| EventTest#shouldStoreEmptyCoordinatorsWhenNoneProvided | B01-C11 | EventTest#shouldCreateEventWithNullOptionalFields |
| EventTest#createFromOrisShouldInitializeEmptyCoordinators | B01-C11 | EventTest#shouldNotSetEventCoordinatorId |
| EventTest#shouldAccumulateMultipleDomainEvents | B01-C12 | EventTest#shouldRegisterEventPublishedEventWhenPublished |
| EventTest#shouldRegisterSanctionedMember | B01-C13 | EventTest#shouldCreateRegistrationFromOrisValues |
| EventFilterTest#nullMeansAllStatuses | B01-C14 | EventFilterTest#noneAllowsAllStatuses |
| EventSynchronizationScenarioIntegrationTest#skipsConflictedEvent | B02-P1 | OrisBulkSyncServiceTest#shouldSeparateConflictRecords; SyncRecordJdbcRepositoryTest#findNonRetiredReturnsConflictedAndFailed (added) |
| EventSynchronizationScenarioIntegrationTest#skipsTerminallyFailedEvent | B02-P1 | OrisBulkSyncServiceTest#shouldSeparateFailedRecords; SyncRecordJdbcRepositoryTest#findNonRetiredReturnsConflictedAndFailed (added) |
| EventSynchronizationIntegrationTest#localEditToOrisOwnedFieldRaisesConflict | B02-P2 | EventSynchronizationScenarioIntegrationTest#conflictingEditSurvivesUntilResolved |
| EventSynchronizationScenarioIntegrationTest#feeOverrideRaisesNoConflict | B02-P3 | EventSynchronizationProjectionTest#categoryFeeOverrideDoesNotAffectProjection (added); EventTest#renamesCategoryMatchedByOrisIdAndKeepsRegistrations (fee override assertion added) |
| EventSynchronizationScenarioIntegrationTest#manuallyAddedCategoryRaisesNoConflict | B02-P3 | EventSynchronizationProjectionTest#fromEvent_omitsManuallyAddedCategories; EventTest#keepsManuallyAddedCategoryWithNullOrisId |
| EventSynchronizationIntegrationTest#changedSiPolicySurvivesSynchronisation | B02-P3 | EventSynchronizationProjectionTest#siPolicyDoesNotAffectProjection (added); EventTest#syncFromOrisKeepsPolicy; EventSynchronizationIntegrationTest#inwardWriteOnExternalChange |
| EventSynchronizationScenarioIntegrationTest#importEnrolsEventForSynchronisation | B02-P4 | OrisEventImportServiceTest#shouldDelegateToPullAndEnroll; EventSynchronizationScenarioIntegrationTest#importedEventIsInStepWithoutScheduledRun |
| EventRegistrationServiceTest#shouldRejectDuplicateRegistration | B02-P5 | EventTest#shouldPreventDuplicateRegistrationForSameMember |
| EventRegistrationServiceTest#shouldRejectRegistrationForNonActiveEvent | B02-P5 | EventTest#shouldFailToRegisterMemberWhenEventIsNotActive (DRAFT row) |
| EventRegistrationServiceTest#shouldRejectRegistrationWhenDeadlinePassed | B02-P5 | EventTest#refusesChange (REGULAR, REGISTER, AFTER_DEADLINE) |
| EventRegistrationServiceTest#shouldAllowRegistrationWhenDeadlineInFuture | B02-P5 | EventTest#regularAcceptsBeforeDeadline (REGISTER) |
| EventRegistrationServiceTest#shouldRegisterMemberWithValidCategory | B02-P5 | EventTest#shouldRegisterMemberWithCategoryWhenEventHasCategories |
| EventRegistrationServiceTest#shouldThrowWhenCategoryRequiredButNotProvided | B02-P5 | EventTest#shouldThrowWhenCategoryMissingForEventWithCategories |
| EventRegistrationServiceTest#shouldRejectUnregistrationOnEventDate | B02-P5 | EventTest#shouldFailToUnregisterMemberOnEventDate |
| EventRegistrationServiceTest#shouldRejectUnregistrationAfterEventDate | B02-P5 | EventTest#shouldFailToUnregisterMemberAfterEventDate |
| EventRegistrationServiceTest#shouldRejectUnregistrationWhenDeadlinePassed | B02-P5 | EventTest#refusesChange (REGULAR, UNREGISTER, AFTER_DEADLINE) |
| EventRegistrationServiceTest#shouldAllowUnregistrationBeforeDeadline | B02-P5 | EventTest#regularAcceptsBeforeDeadline (UNREGISTER row, added) |
| EventRegistrationServiceTest#shouldPropagateRegistrationNotFoundExceptionWhenMemberNotRegistered | B02-P5 | EventTest#shouldThrowWhenMemberNotRegistered (editRegistration) |
| EventManagementServiceTest#shouldRejectUpdateForFinishedEvent | B02-P6 | EventTest#shouldFailToUpdateEventInFinishedStatus |
| EventManagementServiceTest#shouldRejectUpdateForCancelledEvent | B02-P6 | EventTest#shouldFailToUpdateEventInCancelledStatus |
| EventManagementServiceTest#shouldUpdateEventInActiveStatus | B02-P6 | EventTest#shouldUpdateEventInActiveStatus |
| EventManagementServiceTest#shouldCancelActiveEvent | B02-P6 | EventTest#shouldCancelEventFromActive |
| EventManagementServiceTest#shouldDeduplicateDuplicateCoordinator | B02-P6 | none: JDK Set type of the command component |
| EventManagementServiceTest#shouldCreateEventWithoutOptionalFields | B02-P7 | EventManagementServiceTest#shouldSkipValidationWhenNoCoordinatorsOnCreate |
| EventManagementServiceTest#shouldExcludeCancelledEventsForViewerWithoutMemberProfile | B02-P7 | EventManagementServiceTest#shouldExcludeDraftAndCancelledEventsForNonManagerWithoutMemberProfile |
| EventSynchronizationTest#preservesExistingEventTypeWhenNoDisciplineMatch | B02-P8 | EventSynchronizationTest#preservesExistingEventTypeWhenDisciplineIsNull |
| EventSynchronizationTest#fillsEventTypeIdOnSyncWhenEmpty | B02-P8 | EventSynchronizationTest#carriesResolvedEventTypeWithoutSecondOrisRead |
| EventSynchronizationTest#mapsEventIntoProjection | B02-P8 | EventSynchronizationProjectionTest#fromEvent_mapsOrisOwnedFields (now also checks the event id passed to the port) |
| OrisEventImportServiceTest#shouldReturnExistingEventOnRepeatedImport | B02-P9 | OrisEventImportServiceTest#shouldDelegateToPullAndEnroll |
| DisciplineDiscoveryTriggerTest#shouldDelegateToPort | B02-C1 | none: one-line delegation |
| OrisEventRegistrationDiscoveryTriggerTest#shouldDelegateToPort | B02-C1 | none: one-line delegation |
| EventCompletionSchedulerTest#shouldDelegateToPort | B02-C1 | none: one-line delegation |
| EventCompletionSchedulerTest#shouldRunOnTimeAdvanced | B02-C1 | none: one-line delegation |
| CategoryPresetManagementServiceTest#shouldReturnAllPresets | B02-C2 | none: one-line delegation |
| DisciplineManagementServiceTest#shouldReturnRequestedPage | B02-C2 | none: one-line delegation |
| MemberRegistrationSanctionServiceTest#shouldDelegateToBlockRepository | B02-C2 | none: one-line delegation |
| MemberRegistrationSanctionServiceTest#shouldReturnFalseWhenNotBlocked | B02-C2 | none: one-line delegation |
| ImportedOrisEventsServiceTest#shouldStillExcludeCandidateWithRetiredSyncRecord | B02-C3 | SyncRecordJdbcRepositoryTest#findByExternalReferencesIncludesRetired (added) |
| EventActingCapacityTest#actingForEveryoneImpliesActingForEveryMember | B02-C7 | EventActingCapacityTest#actsForEveryoneAtTheEvent, #actsForMemberAtTheEvent |

## Findings not carried out

| Test | Finding id | Reason |
|---|---|---|
| EventManagementServiceTest#hidesDraft | B02-P7 | the named replacement calls `getEvent`; this is the only test that `getEventDetail` hides a draft from a viewer who may not see drafts |
