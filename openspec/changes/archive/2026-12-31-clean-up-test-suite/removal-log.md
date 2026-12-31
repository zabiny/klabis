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

## Final counts

Measured on `cf26107da7c91fcc0e8f23047ee4c76727fdd950` plus the test fixes of the final review.

| Suite | Test files | Test methods in source | Executed tests | Result |
|---|---:|---:|---:|---|
| Backend (`backend/src/test/java`) | 518 files with tests (619 Java files) in 1372 test classes incl. nested | 5174 (4900 `@Test`, 274 `@ParameterizedTest`) | 6157 | 6157 passed, 0 skipped, 0 failed |
| Frontend (`frontend/src`) | 253 | - | 3624 | 3624 passed |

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
| EventFilterCrossModuleTest#shouldFilterByFulltextQuery | B03-P1 | EventJdbcRepositoryTest.FulltextFilter#shouldMatchByPartialName/LocationCaseInsensitive; EventControllerTest#qParamIsPassedAsFulltextQuery |
| EventFilterCrossModuleTest#shouldFilterByRegisteredBy | B03-P1 | EventJdbcRepositoryTest.FilterByRegisteredBy#shouldReturnOnlyEventWithMatchingRegistration; EventControllerTest#registeredByMeIsResolvedToCurrentMemberId; EventManagementServiceTest#shouldRestrictToCallerRegistrations |
| EventFilterCrossModuleTest#shouldApplyFulltextAndRegisteredByAsIntersection | B03-P1 | EventJdbcRepositoryTest#shouldCombineRegisteredByWithFulltext |
| EventFilterCrossModuleTest#shouldReturnEmptyWhenFulltextMatchesNothingCombinedWithRegisteredBy | B03-P1 | EventJdbcRepositoryTest "should return empty when fulltext query matches nothing" (the adapter returns before other criteria apply) |
| EventFilterCrossModuleTest#shouldShowCancelledEventsOnlyWhenRegistered | B03-P1 | EventManagementServiceTest#shouldNarrowCancelledEventsToViewerRegistrations; EventJdbcRepositoryTest.FilterByCancelledVisibleTo |
| EventFilterCrossModuleTest#shouldReturnEmptyPageForUserWithoutMemberProfileFilteringCancelled | B03-P1 | EventManagementServiceTest#shouldNarrowCancelledOnlyRequestToNoStatusForViewerWithoutMemberProfile; EventControllerTest#nullMemberIdIsPassedForUserWithoutMemberProfile; repository empty status set case |
| EventFilterCrossModuleTest#shouldFilterCancelledByOwnRegistration | B03-P1 | EventManagementServiceTest#shouldNarrowCancelledOnlyRequestForMemberViewer; EventJdbcRepositoryTest#shouldReturnOnlyOwnCancelledEventPlusNonCancelledEvents |
| EventFilterCrossModuleTest#shouldReturnEmptyPageWhenMemberRegisteredForNoCancelledEvent | B03-P1 | EventJdbcRepositoryTest#shouldExcludeAllCancelledEventsWhenMemberHasNoCancelledRegistrations |
| EventFilterCrossModuleTest#shouldReturnCancelledEventsWithRegisteredByMe | B03-P1 | EventJdbcRepositoryTest#shouldReturnOwnCancelledEventWhenFilteringByRegisteredBy (added) |
| EventFilterCrossModuleTest#shouldAndFulltextWithCancelledVisibility | B03-P1 | EventJdbcRepositoryTest#shouldCombineWithFulltextPreFilter |
| EventFilterCrossModuleTest#shouldHideCancelledEventNotMatchingFulltextEvenWhenRegistered | B03-P1 | EventJdbcRepositoryTest#shouldCombineWithFulltextPreFilter |
| EventFilterCrossModuleTest#shouldShowAllCancelledEventsToManager | B03-P1 | EventManagementServiceTest#shouldIgnoreViewerMemberIdForManager |
| EventControllerTest#shouldExcludeDraftEventsForRegularUser | B03-C1 | EventManagementServiceTest#shouldExcludeDraftAndCancelledEventsForNonManagerWithoutMemberProfile |
| EventControllerTest#shouldCallListEventsForManager | B03-C1 | EventManagementServiceTest#shouldReturnPaginatedEventsForManager |
| EventControllerTest#shouldReturnEmptyForDraftStatusFilterWithoutManageAuthority | B03-C1 | EventManagementServiceTest#shouldNarrowDraftOnlyRequestToNoStatusForNonManager |
| EventControllerTest#shouldReturnDraftEventsForDraftStatusFilterWithManageAuthority | B03-C1 | EventManagementServiceTest "manager requesting DRAFT status gets DRAFT events" |
| EventControllerTest#shouldReturn404ForDraftEventWithoutManageAuthority | B03-C1 | EventControllerTest#nonCoordinatorGets404; EventManagementServiceTest#shouldThrowEventNotFoundForDraftEventWhenCannotManage |
| EventControllerTest#shouldReturnActiveEventForRegularUser | B03-C1 | EventManagementServiceTest (published event visible); EventControllerTest list tests rendering ACTIVE |
| EventControllerTest#shouldNotIncludeImportAffordanceWhenOrisInactive | B03-C2 | OrisImportDisabledTests#shouldNotExposeImportAffordances |
| EventControllerTest#shouldAcceptPatchWithEventTypeId | B03-C2 | EventControllerTest#shouldPatchOnlyEventTypeId |
| EventControllerTest#linkPresentWhenOfferOnAndAuthorized | B03-C2 | EventControllerTest#accommodationListLinkPresentForEventsRegistrationsUser |
| EventControllerTest#accommodationListLinkAbsentForRegularMember | B03-C2 | EventControllerTest#linkAbsentForUnauthorizedCallerWhenOfferOn |
| EventControllerTest#halAcceptHeaderReturnsHalCollectionUnchanged | B03-C2 | EventControllerTest#eventsRegistrationsAuthorityGets200 (Content-Type and lastName added) and #coordinatorGets200WithAccommodationItems |
| EventControllerTest#nonBlockedMemberReceivesRegisterForEventAffordance | B03-C2 | EventControllerTest#shouldIncludeRegisterAffordanceForActiveEvent |
| EventControllerTest#nonBlockedMemberReceivesRegisterForEventAffordanceOnListItems | B03-C2 | EventControllerTest#allEventsReceiveRegisterForEventAffordanceWhenMemberIsNotBlocked |
| EventControllerTest#shouldNotIncludeRegisterAffordanceWithoutMemberProfile | B03-C2 | EventControllerTest#userWithoutMemberProfileReceivesNoRegisterForEventAffordance (authority and registrations link added) |
| EventControllerTest#forbiddenWhenOfferOff | B03-C3 | EventControllerTest#unauthorizedMemberGets403, #typedForbiddenWhenOfferOff; AccommodationListServiceTest#refusedWithoutOffer |
| EventControllerTest#shouldReturn400ForTooLongMemberInfo | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| EventControllerTest#shouldReturn400WithInvalidData | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| EventControllerTest#shouldReturn400ForBlankCategoryName | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| EventControllerTest#shouldReturn400ForNegativeCategoryFee | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| EventControllerTest#shouldReturn400ForUnknownSiUsage | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| EventControllerTest#shouldRejectMoreThanThreeDeadlines | B03-C5 | EventControllerTest#shouldReturn400ForInvalidField (same input row) |
| DisciplineControllerTest#shouldReturn403ForEventsReadOnly (list, options) | B03-C5 | DisciplineControllerTest.AuthorizationTests#shouldReturn403ForEventsReadOnly (same rows) |
| DisciplineControllerTest#shouldReturn401WhenUnauthenticated (list, options) | B03-C5 | DisciplineControllerTest.AuthorizationTests#shouldReturn401WhenUnauthenticated (same rows) |
| DisciplineControllerTest#shouldReturn403WhenMissingAuthority (list, get, create, update, archive, restore) | B03-C5 | DisciplineControllerTest.AuthorizationTests#shouldReturn403WhenMissingAuthority (same rows) |
| CategoryPresetControllerTest#shouldReturn403WhenMissingAuthority (list, create, delete) | B03-C5 | CategoryPresetControllerTest.AuthorizationTests (same endpoint and authority rows) |
| CategoryPresetControllerTest#shouldReturn403ForEventsReadOnly (get) | B03-C5 | CategoryPresetControllerTest.AuthorizationTests (same endpoint and authority rows) |
| CategoryPresetControllerTest#createForbiddenForEventsRead | B03-C5 | CategoryPresetControllerTest.AuthorizationTests (same endpoint and authority rows) |
| CategoryPresetControllerTest#updateForbiddenForEventsRead | B03-C5 | CategoryPresetControllerTest.AuthorizationTests (same endpoint and authority rows) |
| CategoryPresetControllerTest#deleteForbiddenForEventsRead | B03-C5 | CategoryPresetControllerTest.AuthorizationTests (same endpoint and authority rows) |
| CategoryPresetControllerTest#shouldReturnEmptyCollection | B03-C6 | CategoryPresetControllerTest#shouldExposeCreateCategoryPresetTemplateName |
| DisciplineControllerTest#shouldExcludeArchivedDisciplines | B03-C7 | DisciplineManagementServiceTest#shouldExcludeArchivedDisciplines (added) |
| AttendanceOverviewControllerTest#guardianRefused | B03-C8 | AttendanceOverviewControllerTest.GuardianRefusal#refused, row /api/attendance-overview |
| EventIdJacksonTest#shouldSerializeEventIdAsUuidString | B03-C9 | none: framework-driven Jackson mixin binding |
| EventIdJacksonTest#shouldDeserializeEventIdFromUuidString | B03-C9 | none: framework-driven Jackson mixin binding |
| AccommodationListCsvRendererTest#shouldRenderCsvWithSemicolonDelimiter | B03-C10 | AccommodationListCsvRendererTest#shouldRenderCzechHeaderRow |
| AccommodationListCsvRendererTest#shouldRenderOneRowPerMember | B03-C10 | AccommodationListCsvRendererTest#shouldRenderOneFullRowPerMember |
| AccommodationListCsvRendererTest#shouldMapFirstNameAndLastName | B03-C10 | AccommodationListCsvRendererTest#shouldRenderOneFullRowPerMember |
| AccommodationListCsvRendererTest#shouldCombineAddressIntoSingleColumn | B03-C10 | AccommodationListCsvRendererTest#shouldRenderOneFullRowPerMember |
| AccommodationListCsvRendererTest#shouldRenderEmptyCellForMissingIdentityCardNumber | B03-C10 | AccommodationListCsvRendererTest#shouldRenderEmptyCellsForMissingValues |
| AccommodationListCsvRendererTest#shouldNotRenderNeuvedenoForMissingValues | B03-C10 | AccommodationListCsvRendererTest#shouldRenderEmptyCellsForMissingValues |
| AccommodationListCsvRendererTest#shouldStartWithBomCharacterInString | B03-C10 | AccommodationListCsvRendererTest#shouldStartWithUtf8Bom |
| DeadlinesOrderedValidatorTest#OnUpdateEventRequest#rejectsDecreasingDeadlines | B03-C11 | EventControllerTest#shouldRejectOutOfOrderDeadlinesOnUpdate (field and message added) |
| DeadlinesOrderedValidatorTest#OnUpdateEventRequest#acceptsNonDecreasingDeadlines | B03-C11 | EventControllerTest#shouldAcceptOrderedOrClearedDeadlinesOnUpdate (added) |
| DeadlinesOrderedValidatorTest#OnUpdateEventRequest#acceptsAbsentDeadlines | B03-C11 | EventControllerTest UpdateEventTests patching without deadlines |
| DeadlinesOrderedValidatorTest#OnUpdateEventRequest#acceptsExplicitNull | B03-C11 | EventControllerTest#shouldAcceptOrderedOrClearedDeadlinesOnUpdate, row null (added) |
| DeadlinesOrderedValidatorTest#OnCreateEventRequest#rejectsDecreasingDeadlines | B03-C11 | EventControllerTest#shouldRejectOutOfOrderDeadlines |
| DeadlinesOrderedValidatorTest#OnCreateEventRequest#acceptsNonDecreasingDeadlines | B03-C11 | EventControllerTest#shouldCreateEventWithThreeDeadlines |
| DeadlinesOrderedValidatorTest#OnCreateEventRequest#acceptsNullDeadlines | B03-C11 | EventControllerTest#shouldCreateEventWithValidData |
| DashboardUpcomingRegistrationsLinkProcessorTest#shouldNotAddUpcomingRegistrationsLinkWhenUnauthenticated | B03-C12 | none: unauthenticated callers never reach the dashboard response |
| EventRegistrationCrossModuleTest#shouldReturn409ForDuplicateRegistration | B04-P1 | EventRegistrationControllerTest#shouldReturn409ForDuplicateRegistration; EventTest#shouldPreventDuplicateRegistrationForSameMember |
| EventRegistrationCrossModuleTest#shouldRejectRegistrationForNonActiveEvents | B04-P1 | EventTest#shouldFailToRegisterMemberWhenEventIsNotActive (DRAFT row); EventRegistrationControllerTest#registerReturnsRequiredError (business rule to 400) |
| EventRegistrationCrossModuleTest#shouldProtectPrivacyInRegistrationList | B04-P1 | EventRegistrationControllerTest#shouldListRegistrationsWithoutSiCardNumbers (names of both rows added), #shouldReturn200WithSiCardForOwner |
| EventRegistrationCrossModuleTest#shouldFailUnregistrationOnOrAfterEventDate | B04-P1 | EventTest#shouldFailToUnregisterMemberOnEventDate, #shouldFailToUnregisterMemberAfterEventDate |
| EventRegistrationCrossModuleTest#shouldReturn404WhenNotRegistered | B04-P1 | EventRegistrationControllerTest#shouldReturn404WhenMemberNotRegistered; EventRegistrationServiceTest#notRegistered |
| EventRegistrationCrossModuleTest#shouldNotResolveMeAsRegistrationEndpoint | B04-P1 | none: framework UUID path-variable conversion of a removed endpoint |
| EventRegistrationCrossModuleTest#shouldUpdateSiCardNumberAndPreserveRegisteredAt | B04-P1 | EventTest#shouldUpdateSiCardPreservingIdAndRegisteredAt; EventRegistrationControllerTest#shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority (command SI number added) |
| EventRegistrationCrossModuleTest#shouldUpdateCategoryAndShowInRegistrationList | B04-P1 | EventTest#shouldUpdateCategoryForEventWithCategories; EventRegistrationControllerTest#shouldIncludeCategoryInRegistrationList, #shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority (command category added); EventRegistrationControllerTest#passesCategoryIntoCommand (added) |
| EventRegistrationCrossModuleTest#shouldReturn403WhenEditingAnotherMembersRegistration | B04-P1 | EventRegistrationControllerTest#shouldReturn403WhenActingUserIsNotOwner (self grants added) |
| EventRegistrationCrossModuleTest#shouldAllowSecondMemberToEditOwnRegistration | B04-P1 | EventRegistrationControllerTest#shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority |
| EventRegistrationCrossModuleTest#shouldReturn400WhenEditingRegistrationAfterDeadline | B04-P1 | EventTest#shouldThrowWhenDeadlinePassed (unchanged registration asserted, added); EventRegistrationControllerTest#editReturnsRequiredError (business rule to 400) |
| EventRegistrationCrossModuleTest#shouldRetainSharedChoicesWhenOffersDisabled | B04-P1 | EventTest#editRegistrationRetainsStoredChoicesWhenOffersDisabled; EventJdbcRepositoryTest shared-service choices round trip |
| EventManagementCrossModuleTest#shouldCompleteEventLifecycleFromCreateToFinish | B04-P2 | EventTest#shouldFinishEventFromActive; EventManagementServiceTest#shouldFinishActiveEventsWithPastDates; EventJdbcRepositoryTest#shouldFindActiveEventsWithDateBefore |
| EventManagementCrossModuleTest#shouldCompleteEventLifecycleFromCreateToCancel | B04-P2 | EventTest#shouldCancelEventFromDraft; EventManagementServiceTest#shouldCancelDraftEvent |
| EventManagementCrossModuleTest#shouldListEventsWithPaginationAndStatusFilter | B04-P2 | EventControllerTest#shouldListEventsWithPaginationForManager (page size and total added), #shouldFilterEventsByStatus; EventJdbcRepositoryTest.FilterByStatus |
| EventManagementCrossModuleTest#shouldListEventsWithOrganizerAndDateRangeFilter | B04-P2 | EventControllerTest#organizerParamIsPassedToFilter, #dateFromAndDateToParamsArePassedToFilter; EventJdbcRepositoryTest#shouldFilterEventsByOrganizer, #shouldFilterEventsByDateRange |
| EventManagementCrossModuleTest#shouldShowStatusAppropriateHateoasLinks | B04-P2 | EventControllerTest#shouldGetEventWithHateoasLinks, #shouldNotIncludeRegistrationsLinkForDraftEvent, #shouldIncludeRegisterAffordanceForActiveEvent, #activeEventDetailShouldNotContainFinishEventAffordance (manager templates added) |
| EventManagementCrossModuleTest#shouldReturn404ForNonExistentEventId | B04-P2 | EventControllerTest#shouldReturn404ForNonExistentEvent |
| EventManagementCrossModuleTest#shouldRejectUpdateForFinishedEvent | B04-P2 | EventTest#shouldFailToUpdateEventInFinishedStatus; EventsErrorTypesTest#businessRules |
| EventManagementCrossModuleTest#shouldStoreBaseEntryFeeOnCreate | B04-P2 | EventControllerTest#shouldPassBaseEntryFeeOnCreate (row 250 without currency added), #shouldIncludeBaseEntryFeeInEventDetail |
| EventManagementCrossModuleTest#shouldCreateEventWithOptionalWebsiteUrl | B04-P3 | EventControllerTest#shouldPassWebsiteUrlAndEventTypeOnCreate, #shouldPassBasicFieldsOnUpdate, #shouldReturnWebsiteUrlAndEventTypeOnEventDetail (all added) |
| EventManagementCrossModuleTest#shouldRejectCategoryIdFromAnotherEvent | B04-P3 | EventTest#rejectsUnknownCategoryId; EventsErrorTypesTest#businessRules (unknown-event-category added) |
| EventManagementCrossModuleTest#shouldCreateEventWithoutLocation | B04-P3 | EventControllerTest#shouldCreateEventWithoutLocation (command assertion added), #shouldOmitLocationAndEventTypeWhenNotSet (added) |
| EventManagementCrossModuleTest#shouldCreateEventWithEventTypeAndExposeItInResponse | B04-P3 | EventControllerTest#shouldPassWebsiteUrlAndEventTypeOnCreate, #shouldReturnWebsiteUrlAndEventTypeOnEventDetail (added) |
| EventManagementCrossModuleTest#shouldCreateEventWithoutEventTypeAndOmitFieldFromResponse | B04-P3 | EventControllerTest#shouldOmitLocationAndEventTypeWhenNotSet (added) |
| EventManagementCrossModuleTest#shouldUpdateEventTypeId | B04-P3 | EventControllerTest#shouldPatchOnlyEventTypeId; EventTest#shouldSetChangeAndClearEventTypeOnUpdate (added) |
| EventManagementCrossModuleTest#shouldClearEventTypeIdOnUpdate | B04-P3 | EventControllerTest#shouldClearEventTypeOnUpdate, EventTest#shouldSetChangeAndClearEventTypeOnUpdate (added) |
| EventManagementCrossModuleTest#shouldExposeSharedOfferFlagsInEventList | B04-P3 | EventControllerTest#shouldIncludeSharedOfferFlagsInListItem (added) |
| EventRegistrationControllerTest#shouldRegisterMemberForEvent | B04-P4 | EventRegistrationControllerTest#memberRegistersThemselfAndLocationPointsToTheirRegistration |
| EventRegistrationControllerTest#shouldReturnLocationHeaderWithMemberIdNotMe | B04-P4 | EventRegistrationControllerTest#memberRegistersThemselfAndLocationPointsToTheirRegistration |
| EventRegistrationControllerTest#shouldEditRegistrationAndReturn204WhenActingUserIsOwner | B04-P4 | EventRegistrationControllerTest#shouldAllowOwnerToEditOwnRegistrationWithoutSpecialAuthority |
| EventRegistrationControllerTest#shouldReturn403ForNonOwnerWithoutEventsRegistrations | B04-P4 | EventRegistrationControllerTest#shouldReturn403WhenActingUserIsNotOwner |
| EventRegistrationControllerTest#shouldReturn404WhenNewFalseAndNoRegistration | B04-P4 | EventRegistrationControllerTest#shouldReturn404WhenMemberNotRegistered |
| EventRegistrationControllerTest#shouldOfferEditAndUnregisterToCoordinatorOnDetail | B04-P4 | EventRegistrationControllerTest#shouldReturn200ForCoordinatorWithEditTemplates |
| EventRegistrationControllerTest#shouldGetOwnDefaultsWithRegisterTemplate | B04-P4 | EventRegistrationControllerTest#shouldReturn200WithNullSiCardWhenMemberHasNoSiCard (register template added) |
| EventRegistrationControllerTest#shouldReturn400WhenRegistrationDeadlinePassed | B04-C2 | EventRegistrationControllerTest#registerReturnsRequiredError; EventTest#refusesChange |
| EventRegistrationControllerTest#shouldReturn400WhenUnregistrationDeadlinePassed | B04-C2 | EventRegistrationControllerTest#editReturnsRequiredError (same advice mapping); EventTest#refusesChange |
| EventRegistrationControllerTest#shouldReturn400WhenCategoryIsNotInEventList | B04-C2 | EventRegistrationControllerTest#editReturnsRequiredError; EventTest#shouldThrowWhenCategoryNotInEventList |
| EventRegistrationExcuseControllerTest#trainerExcusesTrainee | B04-P5 | EventRegistrationExcuseControllerTest#guardianExcusesChild |
| OrisEventControllerTest#shouldReturn201OnRepeatedImport | B04-C3 | OrisEventControllerTest#shouldImportEventSuccessfully |
| OrisEventControllerTest#shouldIncludeImportAffordanceWhenOrisActiveAndManager | B04-C3 | OrisEventControllerTest#shouldKeepImportEventAffordanceAlongsideImportBatch |
| OrisEventControllerTest#shouldIncludeImportBatchAffordanceWhenOrisActiveAndManager | B04-C3 | OrisEventControllerTest#shouldKeepImportEventAffordanceAlongsideImportBatch |
| RegisteredListCsvRendererTest#shouldLeaveOrdinaryCellsUntouched | B04-C4 | EventListsControllerTest.RegisteredListEndpoint#managerReadsCsv |
| TransportListCsvRendererTest#shouldNameTheCarByItsDriverAndLeaveNotSeatedMembersWithoutVehicle | B04-C4 | EventListsControllerTest.TransportListEndpoint#managerReadsCsv |
| EventTypesRootPostprocessorTest#shouldNotAddLinkWhenNotAuthenticated | B04-C5 | EventTypeControllerTest#shouldNotExposeLinkForEventsReadOnlyUser (same lacks-authority branch) |
| RegistrationRecordTransactionLinkProcessorTest#shouldNotAddLinkWhenUnauthenticated | B04-C5 | EventRegistrationControllerTest#shouldNotExposeRecordTransactionLinkWithoutFinanceManage (same lacks-authority branch) |
| RegistrationRecordTransactionLinkProcessorTest#shouldNotAddLinkWhenRegisteredMemberIdIsNull | B04-C5 | none: a null member id cannot occur |
| EventTypeControllerTest#shouldReturn403WhenMissingAuthority (list, get, create, update, delete) | B04-C6 | EventTypeControllerTest.AuthorizationTests#shouldReturn403WhenMissingAuthority (same rows) |
| CarpoolRegistrationChangesIntegrationTest#passengerUnregisters | B05-P1 | EventTransportChoiceTest.ThroughTheEvent#unregisteringPassenger |
| CarpoolRegistrationChangesIntegrationTest#passengerChoosesNoTransport | B05-P1 | EventTransportChoiceTest.ThroughTheEvent#passengerStopsWantingTransport; EventRegistrationControllerTest#passesSharedServiceChoicesIntoEditCommand (row NONE added) |
| CarpoolRegistrationChangesIntegrationTest#managementSaveWithNoTransport | B05-P1 | EventTransportChoiceTest.ThroughTheEvent#passengerStopsWantingTransport; EventRegistrationControllerTest#passesSharedServiceChoicesIntoEditCommand (row NONE added) |
| CarpoolRegistrationChangesIntegrationTest#driverSavesOwnTableRow | B05-P1 | EventTransportChoiceTest.ExistingRegistration#reofferingSameSeatsKeepsPassengers (added) |
| CarpoolRegistrationChangesIntegrationTest#managerSavesDriverRow | B05-P1 | EventTransportChoiceTest#anotherUserKeepsCar |
| CarpoolRegistrationChangesIntegrationTest#passengerExcusedAndWithdrawn | B05-P1 | EventTransportChoiceTest.ThroughTheEvent#passengerExcusedAndWithdrawn; EventRegistrationServiceTest#withdrawsExcuseOnApplicationDate (added) |
| CarpoolRegistrationChangesIntegrationTest#driverExcusedAndWithdrawn | B05-P1 | EventTransportChoiceTest.ThroughTheEvent#driverExcusedAndWithdrawn; EventRegistrationServiceTest#withdrawsExcuseOnApplicationDate (added) |
| RegistrationDefaultsAccessIntegrationTest#coordinatorIsDeniedDefaultsOfMember | B05-P2 | EventRegistrationServiceTest#deniesEventCoordinator (added) |
| RegistrationDefaultsAccessIntegrationTest#memberIsDeniedDefaultsOfAnotherMember | B05-P2 | EventRegistrationServiceTest#deniesCallerWithoutAuthorityOverMember |
| RegistrationDefaultsAccessIntegrationTest#memberGetsOwnDefaults | B05-P2 | EventRegistrationServiceTest#returnsEventAndMember; EventRegistrationControllerTest#shouldReturn200WithPrefillWhenPrincipalMatchesMemberId, #shouldReturn200WithNullSiCardWhenMemberHasNoSiCard (register template) |
| RegistrationDefaultsAccessIntegrationTest#sortByRegistrationTimeDescIgnoredWithoutOverviewAccess | B05-P2 | EventRegistrationServiceTest#sortByRegistrationTimeAsUnauthorizedFallsBackToDefault, #sortByRegistrationTimeAsAuthorizedUser |
| GuardianEventRegistrationIntegrationTest.MemberGuardian#noEventWideData | B05-P3 | EventControllerTest#registerMemberOverMembersOnlyGets403, #linkAbsentForRegisterMemberOverMembersOnly (added) |
| GuardianEventRegistrationIntegrationTest.MemberGuardian#deniedUnrelatedMinor | B05-P3 | LegalGuardianGroupRelationshipSourceTest#shouldNotGrantOverOtherMinors; EventRegistrationControllerTest#shouldDenyWhenAuthorityHeldOverDifferentMember, #shouldReturn403WhenApplicationDeniesDefaults, #shouldReturn403WhenActingUserIsNotOwner, #shouldReturn403WhenMemberUnregistersAnotherMember, #plainMemberIsDeniedRegisteringAnotherMember |
| GuardianEventRegistrationIntegrationTest.ExtGuardian#noEventWideData | B05-P3 | EventControllerTest#registerMemberOverMembersOnlyGets403, #linkAbsentForRegisterMemberOverMembersOnly (added) |
| GuardianEventRegistrationIntegrationTest.ExtGuardian#deniedUnrelatedMinor | B05-P3 | LegalGuardianGroupRelationshipSourceTest#shouldNotGrantOverOtherMinors; EventRegistrationControllerTest#shouldDenyWhenAuthorityHeldOverDifferentMember, #shouldReturn403WhenApplicationDeniesDefaults, #shouldReturn403WhenActingUserIsNotOwner, #shouldReturn403WhenMemberUnregistersAnotherMember, #plainMemberIsDeniedRegisteringAnotherMember |
| GuardianEventRegistrationIntegrationTest#managerSeesEventWideData | B05-P3 | EventRegistrationControllerTest#eventsRegistrationsAuthoritySeesRegistrationTime; EventControllerTest#eventsRegistrationsAuthorityGets200, #accommodationListLinkPresentForEventsRegistrationsUser |
| GuardianEventRegistrationIntegrationTest.ExtGuardian#losesAccess | B05-P3 | GuardianEventRegistrationIntegrationTest.MemberGuardian#losesAccess; LegalGuardianGroupRelationshipSourceTest#shouldGrantNothingOverMinorWhoLeft |
| OrisEventRegistrationSyncScenarioIntegrationTest#klabisRegistrationIsAdopted | B05-P4 | EventRegistrationSynchronizationTest#adoptsExistingRegistration |
| OrisEventRegistrationSyncScenarioIntegrationTest#unknownMemberIsIgnored | B05-P4 | OrisEventRegistrationDiscoveryServiceTest#ignoresUnknownMembers; #enrolsNothingWithoutKnownMembers (added) |
| OrisEventRegistrationSyncScenarioIntegrationTest#klabisOrisNoteEditConflicts | B05-P4 | EventRegistrationSynchronizationTest#projectsRegistration (ORIS note is projected); OrisEventRegistrationSyncScenarioIntegrationTest#klabisCategoryEditConflicts (a projection difference conflicts) |
| OrisEventRegistrationSyncScenarioIntegrationTest#internalNoteAndSharedChoicesCauseNothing | B05-P4 | EventRegistrationSynchronizationTest#ignoresInternalNoteAndSharedChoices (added) |
| OrisEventRegistrationSyncScenarioIntegrationTest#outwardNotOffered | B05-P4 | EventRegistrationSynchronizationTest#declaresCapabilities; SynchronizationServiceIntegrationTest#offersResolutionsByCapabilities (row "writes the local side") |
| EventCoordinatorGrantsIntegrationTest#shouldGrantNothingToNonCoordinator | B05-P5 | EventCoordinatorRelationshipSourceTest#shouldGrantNothingWithoutCoordinatedEvents; EventJdbcRepositoryTest#shouldReturnOnlyCoordinatedEventIds |
| EventJdbcRepositoryTest#shouldNotIncludeDraftEventsEvenWithPastDate | B05-P6 | EventJdbcRepositoryTest#shouldFindActiveEventsWithDateBefore |
| EventJdbcRepositoryTest#shouldAndMultipleTokens | B05-P6 | EventJdbcRepositoryTest#shouldExcludeEventsWithMissingToken |
| EventTypeRepositoryAdapterTest#shouldFindByDisciplineId | B05-P6 | EventTypeRepositoryAdapterTest#shouldReturnCompleteDisciplineIds |
| EventJdbcRepositoryTest#shouldReloadLimitedCapacity | B05-C2 | EventJdbcRepositoryTest#shouldReloadBusCapacity (same value as a row) |
| EventJdbcRepositoryTest#shouldReloadCapacityWithNoSubstitutes | B05-C2 | EventJdbcRepositoryTest#shouldReloadBusCapacity (same value as a row) |
| EventJdbcRepositoryTest#shouldReloadCapacityWithUnlimitedSubstitutes | B05-C2 | EventJdbcRepositoryTest#shouldReloadBusCapacity (same value as a row) |
| EventJdbcRepositoryTest#shouldReloadUnlimitedCapacity | B05-C2 | EventJdbcRepositoryTest#shouldReloadBusCapacity (same value as a row) |
| OrisEventEntrySourceAdapterTest#evictsCache | B05-C5 | OrisEventEntriesTest#evictionForcesNewCall; none for the one-line forwarding |
| DisciplinesPropertiesTest#appliesOverride | B05-C6 | none: framework property binding |
| EventIdTest#shouldBeEqualWhenUuidsAreSame | B05-C7 | none: compiler generated record equality |
| EventIdTest#shouldNotBeEqualWhenUuidsAreDifferent | B05-C7 | none: compiler generated record equality |
| EventIdTest#shouldBeEqualToItself | B05-C7 | none: compiler generated record equality |
| EventIdTest#shouldNotBeEqualToNull | B05-C7 | none: compiler generated record equality |
| EventIdTest#shouldCreateEventIdFromUuidString | B05-C7 | EventIdTest#shouldCreateEventIdFromValidUuid |
| EventCategoryTest#shouldBeEqualByValue | B05-C7 | none: compiler generated record equality |
| WebContentRoutingIntegrationTest#silentRenewHtmlIsReachable | B06-P1 | WebContentRoutingIntegrationTest#filterPreservesSuccessfulHtmlResponses |
| MdcFilterIntegrationTest#shouldCleanupMDCAfterRequest | B06-P2 | RequestLoggingFilterTest#skipsAnonymousAuthentication, #clearsMdcWhenChainThrows; anonymous 401 on GET /api/members added to MdcFilterIntegrationTest#shouldExposeTraceIdInMdcDuringTracedRequest |
| OidcUserInfoEndpointTest#shouldReturnUserInfoWithValidAccessToken | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| OidcUserInfoEndpointTest#shouldRejectExpiredAccessToken | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| OidcUserInfoEndpointTest#shouldRejectRequestWithoutOpenidScope | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| OidcUserInfoEndpointTest#shouldReturnOnlySubClaimWithOpenidScopeOnly | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| OidcUserInfoEndpointTest#shouldReturnIsMemberFalseForAdminUserWithProfileScope | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| OidcUserInfoEndpointTest#shouldRejectRequestWithMissingAuthorizationHeader | B06-C1 | none: the class was @Disabled and never ran; claim content is in KlabisAuthorizationServerCustomizerTest (customizeOidcUserInfo), a real /userinfo call in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; token rejection is Spring Authorization Server behaviour |
| MonitoringEndpointsTests#healthEndpointIsAccessible | B06-C2 | none: the class was @Disabled and never ran; framework endpoints, health reachability in ActuatorMetricsTest#healthStaysPublic |
| MonitoringEndpointsTests#infoEndpointIsAccessible | B06-C2 | none: the class was @Disabled and never ran; framework endpoints, health reachability in ActuatorMetricsTest#healthStaysPublic |
| MonitoringEndpointsTests#modulithEndpointIsAccessible | B06-C2 | none: the class was @Disabled and never ran; framework endpoints, health reachability in ActuatorMetricsTest#healthStaysPublic |
| HalFormsCustomizationTest#patchWithoutRequireIsNotDisguised | B06-C4 | none: internal decision with no observable effect; rendered template in HalFormsCustomizationTest#patchWithoutRequire |
| FieldLevelAuthorizationTest#userWithoutAuthoritySeesOnlyPublicField | B06-C5 | FieldLevelAuthorizationTest#userWithoutGrantSeesOnlyPublicField |
| JsonNullableValidationTest#notProvided_notBlank_noViolations | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#notProvided_size_noViolations | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#notProvided_pattern_noViolations | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedNull_notBlank_violation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedNull_size_noViolation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedNull_pattern_noViolation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedBlank_notBlank_violation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedTooLong_size_violation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedValidLength_size_noViolation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedNonMatching_pattern_violation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedMatching_pattern_noViolation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedValidNested_noViolations | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#providedInvalidNested_violation | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JsonNullableValidationTest#notProvided_nested_noViolations | B06-C6 | none: library constraint semantics; project wiring in MoneyTextTest#validatesTheContentOfJsonNullable |
| JwtParamsTest#shouldCreateFromCurrentUserDataWithoutMemberId | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldCreateFromCurrentUserDataWithMemberId | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldCreateFromUserNameAndUserIdUUID | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldCreateFromUserNameAndUserIdObject | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#withMemberIdUUIDShouldAddMemberId | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#withMemberIdObjectShouldAddMemberId | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#withMemberIdNullShouldHandleNull | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#withAuthoritiesShouldReplaceAuthorities | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#addAuthorityShouldAppendToExistingAuthorities | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#addAuthorityShouldWorkWithEmptyAuthorities | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldConvertAuthorityToSimpleGrantedAuthority | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldReturnEmptyCollectionWhenNoAuthorities | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldCreateBasicClaims | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldIncludeMemberIdWhenPresent | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldIncludeAuthoritiesWhenPresent | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldIncludeAllClaimsWhenFullyPopulated | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| JwtParamsTest#shouldReturnIndependentMapOnEachCall | B06-C7 | none: test of a test helper, exercised by every @WithKlabisMockUser test |
| StringEncryptionConverterTest$Encryption#shouldEncryptNonNullString | B06-C8 | SharedEncryptionServiceTest#shouldHandleNull (the converter null guard itself has no unit replacement; null column in MemberRepositoryTest#absentBirthNumberStoresNull) |
| StringEncryptionConverterTest$Encryption#shouldReturnNullForNullInput | B06-C8 | SharedEncryptionServiceTest#shouldHandleNull (the converter null guard itself has no unit replacement; null column in MemberRepositoryTest#absentBirthNumberStoresNull) |
| StringEncryptionConverterTest$Encryption#shouldProduceDifferentEncryptedValuesForSameInput | B06-C8 | SharedEncryptionServiceTest#shouldBeNonDeterministic |
| StringEncryptionConverterTest$Encryption#shouldHandleEmptyString | B06-C8 | SharedEncryptionServiceTest#shouldRoundTripEmptyString (added) |
| StringEncryptionConverterTest$Decryption#shouldDecryptEncryptedStringToOriginalValue | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| StringEncryptionConverterTest$Decryption#shouldReturnNullForNullInput | B06-C8 | SharedEncryptionServiceTest#shouldHandleNull (the converter null guard itself has no unit replacement; null column in MemberRepositoryTest#absentBirthNumberStoresNull) |
| StringEncryptionConverterTest$Decryption#shouldHandleEmptyString | B06-C8 | SharedEncryptionServiceTest#shouldRoundTripEmptyString (added) |
| StringEncryptionConverterTest$RoundTrip#shouldMaintainOriginalValueAfterEncryptDecryptCycle | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| StringEncryptionConverterTest$RoundTrip#shouldHandleCzechBirthNumberFormat | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| StringEncryptionConverterTest$RoundTrip#shouldHandleBirthNumberWithoutSlash | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| StringEncryptionConverterTest$RoundTrip#shouldHandleBirthNumberForWomen | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| StringEncryptionConverterTest$RoundTrip#shouldHandleBirthNumberForWomen2000s | B06-C8 | SharedEncryptionServiceTest#shouldRoundTrip; converter wiring in MemberRepositoryTest#storedColumnIsNotPlaintext (read-back added) |
| KlabisJwtAuthenticationTokenTest#shouldCreateTokenWithUserIdOnly | B06-C10 | KlabisJwtAuthenticationConverterTest#shouldConvertJwtWithUserIdOnly |
| KlabisJwtAuthenticationTokenTest#shouldCreateTokenWithMemberIdNull | B06-C10 | KlabisJwtAuthenticationConverterTest#shouldConvertJwtWithUserIdOnly |
| KlabisJwtAuthenticationTokenTest#shouldCreateTokenWithUserIdAndMemberId | B06-C10 | KlabisJwtAuthenticationConverterTest#shouldConvertJwtWithUserIdAndMemberId |
| KlabisJwtAuthenticationTokenTest#shouldExtendJwtAuthenticationToken | B06-C10 | KlabisJwtAuthenticationConverterTest#shouldLoadSnapshotAnewForNextToken (empty snapshot, no authorities); getToken() none: superclass |
| KlabisJwtAuthenticationTokenTest#shouldExposeSnapshotAuthoritiesAsGrantedAuthorities | B06-C10 | KlabisJwtAuthenticationConverterTest#shouldTakeUserAuthoritiesFromSnapshotNotFromClaim |
| KlabisJwtAuthenticationConverterTest#shouldConvertJwtWithoutMemberId | B06-C11 | KlabisJwtAuthenticationConverterTest#shouldConvertJwtWithUserIdOnly |
| MvcExceptionHandlerTest#constraintViolation | B06-C12 | MvcExceptionHandlerConstraintViolationTest#shouldOmitParameterErrorsWhenNoViolations (type assertion added) |
| JavaMailEmailServiceAdapterTest#shouldHandleSendFailuresGracefully | B06-C13 | JavaMailEmailServiceAdapterTest#shouldLogSendFailureWithoutPersonalData |
| OrisClubKeyManagementServiceTest#storeDelegates | B06-C14 | none: one-line delegation |
| OrisClubKeyManagementServiceTest#clearDelegates | B06-C14 | none: one-line delegation |
| OrisClubKeyManagementServiceTest#isSetDelegates | B06-C14 | none: one-line delegation |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClient | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithRefreshTokenGrant | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithAuthorizationCodeGrant | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldNotHaveClientCredentialsGrant | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithClientSecretPost | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithPkce | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithLocalhostRedirectUri | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithPostLogoutRedirectUri | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldBeIdempotentOnSecondBootstrap | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| LocalDevRefreshTokenFlowTest#shouldRegisterLocalDevClientWithFrontendScope | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterLocalDevClient (grants, auth method, PKCE, both URIs, scopes, bootstrap called twice) |
| OidcRegisteredClientsBootstrapTest#shouldRegisterBothPostLogoutRedirectUris | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterWebClient |
| OidcRegisteredClientsBootstrapTest#shouldRegisterKlabisWebWithFrontendScope | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterWebClient |
| OidcRegisteredClientsBootstrapTest#shouldNotRegisterLocalDevClientWithoutLocalDevProfile | B07-P1 | OidcRegisteredClientsBootstrapTest#shouldRegisterWebClient, #shouldNotRegisterWithoutLocalProfiles |
| TestClientBootstrapProfilesTest#shouldRegisterWithLocalProfiles | B07-P1 | moved unchanged into OidcRegisteredClientsBootstrapTest |
| TestClientBootstrapProfilesTest#shouldNotRegisterWithoutLocalProfiles | B07-P1 | moved unchanged into OidcRegisteredClientsBootstrapTest |
| PasswordChangeControllerTest#successPath_returns204 | B07-P2 | PasswordChangeControllerTest#shouldChangePasswordOfAuthenticatedUser |
| PasswordChangeControllerTest#passwordUpdatedInDatabase | B07-P2 | PasswordChangeServiceTest#shouldSaveHashOfNewPassword |
| PasswordChangeControllerTest#wrongCurrentPassword_returns400 | B07-P2 | PasswordChangeControllerTest#shouldReportWrongCurrentPassword |
| PasswordChangeControllerTest#wrongCurrentPassword_doesNotChangeStoredPassword | B07-P2 | PasswordChangeServiceTest#shouldSaveNothingWhenCurrentPasswordIsWrong |
| PasswordChangeControllerTest#weakNewPassword_tooShort_returns400 | B07-P2 | PasswordChangeControllerTest#shouldReportUnmetPasswordRequirements, PasswordChangeServiceTest#shouldSaveNothingWhenNewPasswordIsWeak |
| PasswordChangeControllerTest#weakNewPassword_noUppercase_returns400 | B07-P2 | PasswordComplexityValidatorTest#shouldRejectPassword (same input added) + PasswordChangeControllerTest#shouldReportUnmetPasswordRequirements |
| PasswordChangeControllerTest#weakNewPassword_noSpecialChar_returns400 | B07-P2 | PasswordComplexityValidatorTest#shouldRejectPassword (same input added) + PasswordChangeControllerTest#shouldReportUnmetPasswordRequirements |
| PasswordChangeControllerTest#unauthenticated_returns401 | B07-P2 | PasswordChangeControllerTest#shouldReturn401ToAnonymousRequest |
| PasswordChangeControllerTest#blankCurrentPassword_returns400 | B07-P2 | PasswordChangeControllerTest#shouldReturn400ForBlankField |
| PasswordChangeControllerTest#blankNewPassword_returns400 | B07-P2 | PasswordChangeControllerTest#shouldReturn400ForBlankField |
| PasswordSetupRequestSecurityIntegrationTest#foreignEmailGetsSameResponseAndSendsNoMail | B07-P3 | PasswordSetupServiceTest#shouldSendNothingWhenEmailDoesNotMatchActivationContact + MemberTest#rejectsOtherAddress + PasswordSetupControllerTest#shouldReturnErrorForUnsupportedOperation (fixed anonymous response) |
| PasswordSetupRequestSecurityIntegrationTest#matchingEmailGetsSameResponseAndSendsMail | B07-P3 | PasswordSetupServiceTest#shouldGenerateNewTokenForPendingActivationUser + MemberActivationContactVerifierTest#matchesAdultMembersOwnEmail; real wiring in MemberLifecycleCrossModuleTest |
| UserMementoTest#shouldCreateMementoFromUserWithBasicFields | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldCreateMementoFromUserWithAllFields | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldCreateMementoFromUserWithPendingActivationStatus | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldCopyAuditMetadataWhenPresent | B07-C1 | UserJdbcRepositoryTest#shouldReadBack* (createdAt, version), #shouldPopulateModifiedAtOnSave |
| UserMementoTest#shouldSetIsNewTrueForNewUserWithoutAuditMetadata | B07-C1 | UserJdbcRepositoryTest#shouldSaveNewUser, #shouldIncrementVersionOnUpdate (insert and update through the repository) |
| UserMementoTest#shouldSetIsNewFalseForExistingUserWithAuditMetadata | B07-C1 | UserJdbcRepositoryTest#shouldSaveNewUser, #shouldIncrementVersionOnUpdate (insert and update through the repository) |
| UserMementoTest#shouldReconstructUserFromMementoWithBasicFields | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldReconstructUserFromMementoWithAllFields | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldReconstructUserWithPendingActivationStatus | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldReconstructAuditMetadataWhenPresent | B07-C1 | UserJdbcRepositoryTest#shouldReadBack* (createdAt, version), #shouldPopulateModifiedAtOnSave |
| UserMementoTest#shouldPreserveAllDataInRoundTripConversion | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldPreserveAuditMetadataInRoundTripConversion | B07-C1 | UserJdbcRepositoryTest#shouldReadBack* (createdAt, version), #shouldPopulateModifiedAtOnSave |
| UserMementoTest#shouldReturnAuditMetadataValueObject | B07-C1 | UserJdbcRepositoryTest#shouldReadBack* (createdAt, version), #shouldPopulateModifiedAtOnSave |
| UserMementoTest#shouldReturnNullForNewUserWithoutAuditMetadata | B07-C1 | UserJdbcRepositoryTest#shouldReadBack* (createdAt, version), #shouldPopulateModifiedAtOnSave |
| UserMementoTest#shouldDelegateGetDomainEventsToUser | B07-C1 | UserJdbcRepositoryTest#shouldPublishUserCreatedEventOnSave |
| UserMementoTest#shouldDelegateClearDomainEventsToUser | B07-C1 | UserJdbcRepositoryTest#shouldPublishUserCreatedEventOnSave |
| UserMementoTest#shouldHandleNullUserReferenceGracefully | B07-C1 | UserJdbcRepositoryTest#shouldPublishUserCreatedEventOnSave (null-reference guard: none, unreachable through the repository) |
| UserMementoTest#shouldHandleClearDomainEventsWithNullUserReference | B07-C1 | UserJdbcRepositoryTest#shouldPublishUserCreatedEventOnSave (null-reference guard: none, unreachable through the repository) |
| UserMementoTest#shouldReturnCorrectId | B07-C1 | UserJdbcRepositoryTest#shouldReadBackActiveUser, #shouldReadBackPendingActivationUser, #shouldReadBackUserWithAltUsername |
| UserMementoTest#shouldReturnIsNewTrueForNewMemento | B07-C1 | UserJdbcRepositoryTest#shouldSaveNewUser, #shouldIncrementVersionOnUpdate (insert and update through the repository) |
| UserMementoTest#shouldReturnIsNewFalseForExistingMemento | B07-C1 | UserJdbcRepositoryTest#shouldSaveNewUser, #shouldIncrementVersionOnUpdate (insert and update through the repository) |
| UserJdbcRepositoryTest#shouldSaveUserWithMultipleRoles | B07-C2 | UserJdbcRepositoryTest#shouldSaveNewUser; authorities in UserPermissionsRepositoryTest |
| UserJdbcRepositoryTest#shouldSaveUserWithMultipleAuthorities | B07-C2 | UserJdbcRepositoryTest#shouldSaveNewUser; authorities in UserPermissionsRepositoryTest |
| UserJdbcRepositoryTest#shouldLoadRolesCollection | B07-C2 | UserJdbcRepositoryTest#shouldFindUserById; authorities in UserPermissionsRepositoryTest |
| UserJdbcRepositoryTest#shouldLoadAuthoritiesJson | B07-C2 | UserJdbcRepositoryTest#shouldFindUserById; authorities in UserPermissionsRepositoryTest |
| PasswordSetupTokenJdbcRepositoryTest#shouldCountAllSavedTokens | B07-C3 | none: asserted only the test helper query |
| PasswordSetupTokenJdbcRepositoryTest#shouldReturnZeroWhenNoTokensExist | B07-C3 | none: asserted only the test helper query |
| PasswordSetupTokenJdbcRepositoryTest#shouldPopulateCreatedAtOnSave | B07-C3 | PasswordSetupTokenJdbcRepositoryTest#shouldSaveNewToken, #shouldPersistCreatedAtCorrectly |
| PasswordSetupTokenJdbcRepositoryTest#shouldCalculateCorrectExpirationTime | B07-C3 | PasswordSetupTokenTest#shouldCalculateCorrectExpirationTime + PasswordSetupTokenJdbcRepositoryTest#shouldPersistExpiresAtCorrectly |
| PasswordComplexityValidatorTest#shouldAcceptValidComplexPassword | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectBlankPassword | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldRejectShortPassword | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithoutUppercase | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithoutLowercase | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithoutDigit | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithoutSpecialCharacter | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithMultipleComplexityIssues | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithAllSpecialCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSpaces | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectPasswordExactly11Characters | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordExactly12CharactersBoundary | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordExactly13Characters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptVeryLongPassword | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithExclamationMark | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithAtSign | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithHash | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithDollarSign | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithPercent | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithCaret | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithAmpersand | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithAsterisk | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithParenthesis | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithUnderscore | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithPlus | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithMinus | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithEquals | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSquareBrackets | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithCurlyBraces | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSemicolon | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithColon | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSingleQuote | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithDoubleQuote | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithPipe | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithComma | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithPeriod | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithLessThanGreaterThan | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithQuestionMark | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSlash | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithBackslash | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithBacktick | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithAllUppercase | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithAllLowercase | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithMixedCasing | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSingleUppercaseLetter | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSingleLowercaseLetter | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithSingleDigit | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithMultipleDigits | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithDigitsAndSpecialAndMixedCase | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithNoDigits | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithLeadingWhitespace | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithTrailingWhitespace | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithMultipleSpaces | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithTabs | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithNewlines | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectNullPasswordBasic | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldRejectEmptyPassword | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithOnlySpaces | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithOnlyTabs | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithMixedWhitespaceOnly | B07-C5 | PasswordComplexityValidatorTest#shouldRequirePassword (same input) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithAccentedCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithCyrillicCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithGreekCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithChineseCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithJapaneseCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithEmoji | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithMathematicalSymbols | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldRejectPasswordWithOnlySpecialCharsAndDigits | B07-C5 | PasswordComplexityValidatorTest#shouldRejectPassword (same input, exact violations and message) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordAtMinimumLengthWithMinimalRequirements | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWhereSpecialCharacterIsAtDifferentPositions | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWhereDigitIsAtDifferentPositions | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| PasswordComplexityValidatorTest#shouldAcceptPasswordWithRepeatedCharacters | B07-C5 | PasswordComplexityValidatorTest#shouldAcceptValidPassword (same inputs) |
| AuthorityValidatorTest#shouldAcceptValidAuthorityEnums | B07-C7 | PermissionServiceTest#shouldUpdateUserAuthoritiesWithValidAuthorities |
| AuthorityValidatorTest#shouldAcceptSingleAuthorityEnum | B07-C7 | PermissionServiceTest#shouldUpdateUserAuthoritiesWithValidAuthorities |
| AuthorityValidatorTest#shouldAcceptAllAuthorityEnums | B07-C7 | PermissionServiceTest#shouldUpdateUserAuthoritiesWithValidAuthorities |
| AuthorityValidatorTest#shouldThrowExceptionForNullAuthorityEnums | B07-C7 | PermissionServiceTest#shouldThrowExceptionForNullAuthorities |
| AuthorityValidatorTest#shouldAcceptEmptyAuthorityEnums | B07-C7 | PermissionServiceTest#shouldAllowEmptyAuthorities |
| AuthorityValidatorTest#shouldNotAllowInstantiation | B07-C7 | none: constructor guard of a utility class |
| TokenHashTest#shouldRejectNullPlainTokenForHashing | B07-C8 | TokenHashTest#shouldRejectBlankPlainTokenForHashing |
| TokenHashTest#shouldRejectEmptyPlainTokenForHashing | B07-C8 | TokenHashTest#shouldRejectBlankPlainTokenForHashing |
| TokenHashTest#shouldHandleEdgeCaseWithEmptyTokenString | B07-C8 | TokenHashTest#shouldRejectBlankPlainTokenForHashing |
| TokenHashTest#shouldProduceDeterministicHashes | B07-C8 | TokenHashTest#shouldProduceSameHashForSameInput |
| TokenHashTest#shouldUseConstantTimeComparisonForSecurity | B07-C8 | TokenHashTest#shouldMatchCorrectPlainToken |
| TokenHashTest#constantTimeComparisonReturnsTrueForMatchingStrings | B07-C8 | TokenHashTest#shouldMatchCorrectPlainToken |
| TokenHashTest#constantTimeComparisonPreventsEarlyExitOnCompleteMatch | B07-C8 | TokenHashTest#shouldMatchCorrectPlainToken |
| TokenHashTest#constantTimeComparisonReturnsFalseForNonMatchingStrings | B07-C8 | TokenHashTest#shouldNotMatchIncorrectPlainToken (parameterized with shorter and longer tokens) |
| TokenHashTest#constantTimeComparisonReturnsFalseForDifferentLengthStrings | B07-C8 | TokenHashTest#shouldNotMatchIncorrectPlainToken (parameterized with shorter and longer tokens) |
| TokenHashTest#immediateRejectionForDifferentLengthHashesIsAcceptable | B07-C8 | TokenHashTest#shouldNotMatchIncorrectPlainToken (parameterized with shorter and longer tokens) |
| TokenHashTest#timingIndependentOfDifferencePositionEarly | B07-C8 | none: wall-clock assertions that cannot detect a non-constant-time compare (two were @Disabled); match results in TokenHashTest#constantTimeComparisonHandlesSingleCharacterDifferences |
| TokenHashTest#timingIndependentOfDifferencePositionMiddle | B07-C8 | none: wall-clock assertions that cannot detect a non-constant-time compare (two were @Disabled); match results in TokenHashTest#constantTimeComparisonHandlesSingleCharacterDifferences |
| TokenHashTest#timingIndependentOfDifferencePositionLate | B07-C8 | none: wall-clock assertions that cannot detect a non-constant-time compare (two were @Disabled); match results in TokenHashTest#constantTimeComparisonHandlesSingleCharacterDifferences |
| TokenHashTest#timingVariationsMinimalRegardlessOfDifferencePosition | B07-C8 | none: wall-clock assertions that cannot detect a non-constant-time compare (two were @Disabled); match results in TokenHashTest#constantTimeComparisonHandlesSingleCharacterDifferences |
| TokenHashTest#comparisonTimeShouldNotLeakTokenSimilarity | B07-C8 | none: wall-clock assertions that cannot detect a non-constant-time compare (two were @Disabled); match results in TokenHashTest#constantTimeComparisonHandlesSingleCharacterDifferences |
| UserTest#shouldCreateAdminUser | B07-C9 | UserTest#shouldCreateUserWithActiveStatus (id and username added), #shouldStoreProvidedPasswordHash |
| UserTest#shouldCreateMemberUser | B07-C9 | UserTest#shouldCreateUserWithActiveStatus (id and username added), #shouldStoreProvidedPasswordHash |
| UserTest#shouldCreateUserWithCustomAccountStatus | B07-C9 | UserTest#shouldCreateUserWithPendingActivationStatus (id, username, not authenticatable added) |
| UserTest#shouldCreateUserWithPendingActivation | B07-C9 | UserTest#shouldCreateUserWithPendingActivationStatus (id, username, not authenticatable added) |
| UserTest#shouldBeAuthenticatableAfterActivation | B07-C9 | UserTest#shouldActivateUserWithNewPassword |
| UserTest#shouldNotBeEnabled | B07-C9 | UserTest#shouldNotBeAuthenticatableWhenPendingActivation |
| UserTest#shouldBeEnabled | B07-C9 | UserTest#shouldBeAuthenticatableWhenActiveAndEnabled |
| UserTest#shouldBeEqualBasedOnId | B07-C9 | UserTest#shouldHaveUniqueId (users with different IDs are not equal, added) |
| UserTest#shouldMaintainNonAuthenticationFlagsWhenSuspending | B07-C9 | UserTest#shouldSuspendActiveUser |
| UserTest#shouldNotBeAuthenticatableAfterSuspend | B07-C9 | UserTest#shouldSuspendActiveUser |
| UserTest#shouldMaintainNonAuthenticationFlagsWhenResuming | B07-C9 | UserTest#shouldResumeSuspendedUser |
| UserTest#shouldBeAuthenticatableAfterResume | B07-C9 | UserTest#shouldResumeSuspendedUser |
| UserTest$CreatedUserWithUsernameOnly#shouldRequireUsername | B07-C9 | UserTest#shouldRequireRegistrationNumberForPendingActivation |
| UserTest$CreatedUserWithPasswordHash#shouldRequireUsername | B07-C9 | UserTest#shouldRejectNullUserName |
| UserTest$CreatedUserWithPasswordHash#shouldRequirePasswordHash | B07-C9 | UserTest#shouldRejectNullPasswordHash |
| PasswordSetupTokenTest#shouldDetectNonExpiredToken | B07-C10 | PasswordSetupTokenTest#shouldGenerateTokenForUserWithValidityPeriod |
| PasswordSetupTokenTest#shouldDetectUnusedToken | B07-C10 | PasswordSetupTokenTest#shouldGenerateTokenForUserWithValidityPeriod |
| PasswordSetupTokenTest#shouldValidateTokenWhenNotExpiredAndNotUsed | B07-C10 | PasswordSetupTokenTest#shouldGenerateTokenForUserWithValidityPeriod |
| PasswordSetupTokenTest#shouldDetectUsedToken | B07-C10 | PasswordSetupTokenTest#shouldMarkTokenAsUsed |
| PasswordSetupTokenTest#shouldNotValidateTokenWhenUsed | B07-C10 | PasswordSetupTokenTest#shouldMarkTokenAsUsed |
| PasswordSetupTokenTest#shouldNotValidateTokenWhenExpired | B07-C10 | PasswordSetupTokenTest#shouldDetectExpiredToken |
| PasswordSetupTokenTest#shouldHandleVeryShortValidityPeriod | B07-C10 | PasswordSetupTokenTest#shouldCalculateCorrectExpirationTime (PT1S, P7D) |
| PasswordSetupTokenTest#shouldHandleVeryLongValidityPeriod | B07-C10 | PasswordSetupTokenTest#shouldCalculateCorrectExpirationTime (PT1S, P7D) |
| PasswordSetupTokenTest#shouldImplementEqualsBasedOnId | B07-C10 | PasswordSetupTokenTest#shouldImplementEqualsAndHashCodeBasedOnId |
| PasswordSetupTokenTest#shouldImplementHashCodeBasedOnId | B07-C10 | PasswordSetupTokenTest#shouldImplementEqualsAndHashCodeBasedOnId |
| PasswordSetupServiceTest#shouldMatchEmailTrimmedAndCaseInsensitive | B07-C11 | MemberTest#matchesOwnEmail |
| PasswordSetupServiceTest#shouldInvalidateExistingTokensBeforeGeneratingNewOne | B07-C11 | PasswordSetupServiceTest#shouldGenerateTokenForPendingActivationUser |
| KlabisAuthorizationServerCustomizerTest#shouldAddUserIdClaimWhenUserDetailsExist | B07-C12 | KlabisAuthorizationServerCustomizerTest#shouldAddAllClaimsForUserWithMemberProfile |
| KlabisAuthorizationServerCustomizerTest#shouldAddMemberIdClaimWhenMemberExists | B07-C12 | KlabisAuthorizationServerCustomizerTest#shouldAddAllClaimsForUserWithMemberProfile |
| KlabisAuthorizationServerCustomizerTest#shouldAddAllClaimsWithBothScopes | B07-C12 | KlabisAuthorizationServerCustomizerTest#shouldAddIsMemberTrueAndProfileClaims, #shouldAddEmailClaimsWhenMemberHasEmail |
| KlabisAuthorizationServerCustomizerTest#shouldNotAddEmailClaimsWithoutEmailScope | B07-C12 | KlabisAuthorizationServerCustomizerTest#shouldAddIsMemberTrueAndProfileClaims (the two doesNotContainKey merged there) |
| PermissionControllerTest#shouldReturnLocationHeaderPointingToPermissionsResource | B07-C13 | PermissionControllerTest#shouldReturn204WhenAuthorized |
| PermissionControllerTest#shouldReturn204WithNoBody | B07-C13 | PermissionControllerTest#shouldReturn204WhenAuthorized |
| PermissionControllerTest#shouldAcceptGroupsTrainingWhenEnabled | B07-C13 | PermissionControllerTest#shouldAcceptColonFormatAuthorities (parameterized, exact authority set) |
| PermissionControllerTest#shouldAcceptTagsAssign | B07-C13 | PermissionControllerTest#shouldAcceptColonFormatAuthorities (parameterized, exact authority set) |
| PermissionControllerTest#shouldRemoveGroupsTrainingWhenDisabled | B07-C13 | PermissionControllerTest#shouldAcceptColonFormatAuthorities (parameterized, exact authority set) |
| UserServiceImplTest#shouldReturnUserWhenFound | B07-C14 | none: one-line delegation |
| UserServiceImplTest#shouldReturnEmptyWhenNotFound | B07-C14 | none: one-line delegation |
| UserServiceImplTest#shouldDelegateToRepository | B07-C14 | none: one-line delegation |
| PermissionServiceTest#shouldCreateNewPermissionsWhenUserHasNoExistingPermissions | B07-C15 | PermissionServiceTest#shouldAlwaysPersistStandardAuthoritiesEvenWhenNotInRequest (MEMBERS_MANAGE and userId added) |
| PermissionServiceTest#shouldPreserveUserIdWhenUpdatingAuthorities | B07-C15 | PermissionServiceTest#shouldUpdateUserAuthoritiesWithValidAuthorities (returned userId added) |
| UserPermissionsTest#shouldHaveReadableToString | B07-C17 | none: trivial toString |
| UserPermissionsGrantFormTest#shouldRejectAuthorityNotGrantableOverAll | B07-C18 | UserPermissionsTest#shouldRejectAuthorityNotGrantableOverAllOnEveryWritePath |
| UserPermissionsGrantFormTest#shouldAcceptAuthoritiesGrantableOverAll | B07-C18 | UserPermissionsTest#shouldAcceptAllGrantableAuthoritiesOnEveryWritePath |
| UserPermissionsGrantFormTest#shouldAcceptAllGrantableAuthoritiesOnEveryWritePath | B07-C18 | UserPermissionsTest#shouldAcceptAllGrantableAuthoritiesOnEveryWritePath |
| AuthorityTest#shouldExposeNotificationsManageSettingsAsSpecificOnlyAuthority | B07-C19 | AuthorityTest#shouldExposeWireValue + #shouldDeclareTargetTypeAndGrantForms + the derived-list tests |
| AuthorityTest#shouldExposeFinanceViewAsMemberTargetedSpecificAuthority | B07-C19 | AuthorityTest#shouldExposeWireValue + #shouldDeclareTargetTypeAndGrantForms + the derived-list tests |
| AuthorityTest#shouldExposeViewProfileAsMemberTargetedSpecificAuthority | B07-C19 | AuthorityTest#shouldExposeWireValue + #shouldDeclareTargetTypeAndGrantForms + the derived-list tests |
| AuthorityTest#shouldExposeSelectMembershipFeeTypeAsMemberTargetedSpecificAuthority | B07-C19 | AuthorityTest#shouldExposeWireValue + #shouldDeclareTargetTypeAndGrantForms + the derived-list tests |
| AuthorityTest#shouldExposeProfileEditingWireValue | B07-C19 | AuthorityTest#shouldExposeWireValue + #shouldDeclareTargetTypeAndGrantForms + the derived-list tests |
| AuthorityTest#shouldNotOfferCoordinatorAuthoritiesForDirectGrant | B07-C19 | AuthorityTest#shouldDeclareTargetTypeAndGrantForms + #shouldDeriveAssignableAuthoritiesFromGrantForms + #shouldDeriveGrantableOverAllFromGrantForms |
| AuthorityTest#shouldNotOfferGroupOwnershipForDirectGrant | B07-C19 | AuthorityTest#shouldDeclareTargetTypeAndGrantForms + #shouldDeriveAssignableAuthoritiesFromGrantForms + #shouldDeriveGrantableOverAllFromGrantForms |
| AuthorityTest#shouldNotOfferProfileEditingForDirectGrant | B07-C19 | AuthorityTest#shouldDeclareTargetTypeAndGrantForms + #shouldDeriveAssignableAuthoritiesFromGrantForms + #shouldDeriveGrantableOverAllFromGrantForms |
| AuthorityTest#shouldDeriveHoldableOverTargetsFromGrantForms | B07-C19 | AuthorityTest#shouldHaveExpectedAuthoritiesHoldableOverTargets + #shouldDeclareTargetTypeAndGrantForms |
| UserIdTest#shouldThrowExceptionWhenStringIsNull | B07-C20 | UserIdTest#shouldThrowExceptionWhenStringIsNullOrBlank |
| UserIdTest#shouldThrowExceptionWhenStringIsBlank | B07-C20 | UserIdTest#shouldThrowExceptionWhenStringIsNullOrBlank |
| UserIdTest#shouldThrowExceptionWhenStringIsEmpty | B07-C20 | UserIdTest#shouldThrowExceptionWhenStringIsNullOrBlank |
| UserIdTest#shouldThrowExceptionWhenStringHasInvalidFormat | B07-C20 | UserIdTest#shouldThrowExceptionWhenStringIsInvalidUUID |
| UserIdTest#shouldConsiderSameUUIDsAsEqual | B07-C20 | none: record equals/hashCode/toString |
| UserIdTest#shouldConsiderDifferentUUIDsAsNotEqual | B07-C20 | none: record equals/hashCode/toString |
| UserIdTest#shouldHaveCorrectToStringRepresentation | B07-C20 | none: record equals/hashCode/toString |
| UserIdTest#shouldReturnUUIDFromGetter | B07-C20 | UserIdTest#shouldCreateUserIdWithValidUUID |
| UserIdTest#shouldCreateUserIdWithRandomUUID | B07-C20 | UserIdTest#shouldCreateUserIdWithValidUUID |
| UserCreatedEventTest#shouldCreateEventWithExplicitValues | B07-C20 | none: record accessors |
| UserCreatedEventTest#shouldThrowExceptionForNullEventId | B07-C20 | UserCreatedEventTest#shouldRejectMissingValue |
| UserCreatedEventTest#shouldThrowExceptionForNullUserId | B07-C20 | UserCreatedEventTest#shouldRejectMissingValue |
| UserCreatedEventTest#shouldThrowExceptionForNullUsername | B07-C20 | UserCreatedEventTest#shouldRejectMissingValue |
| UserCreatedEventTest#shouldThrowExceptionForNullAccountStatus | B07-C20 | UserCreatedEventTest#shouldRejectMissingValue |
| UserCreatedEventTest#shouldThrowExceptionForNullOccurredAt | B07-C20 | UserCreatedEventTest#shouldRejectMissingValue |
| UserCreatedEventTest#shouldReturnFalseWhenActive | B07-C20 | UserCreatedEventTest#shouldReturnFalseForOtherStatuses |
| UserCreatedEventTest#shouldReturnFalseWhenSuspended | B07-C20 | UserCreatedEventTest#shouldReturnFalseForOtherStatuses |
| OidcIdTokenGenerationTest#shouldCreateAuthorizationServerSettings | B07-C21 | none: one-line builder |
| OidcIdTokenGenerationTest#shouldProvideJwtCustomizer | B07-C21 | AccessTokenAuthoritiesClaimTest (calls jwtCustomizer()) |
| OidcFlowCrossModuleTest#shouldCompleteOidcFlow_authorize_token_userinfo | B07-C22 | none: was @Disabled; login and token claims in OidcAltUsernameLoginTest#tokensCarryUsernameForUsernameLogin, userinfo sub in AccessTokenAudienceFlowTest#oidcOnlyTokenIsNotForTheApi; discovery metadata has no replacement |
| InvocationRulesTest#shouldKeepOneTargetParameterPerKind | B07-C23 | AuthorizationEvaluatorTest#shouldAllowMemberKindAuthorityOverMemberTarget, #shouldAllowEventKindAuthorityOverEventTarget, #shouldPassAuthorityWhoseKindHasNoIdentifiedTargetOnlyOverEverything |
| InvocationRulesTest#shouldHaveNoTargetsWithoutTargetIdParameters | B07-C23 | AuthorizationEvaluatorTest#shouldNotTakeParameterWithoutTargetIdAsTarget (added) |
| InvocationRulesTest#shouldRejectTwoTargetParametersOfTheSameKind | B07-C23 | AuthorizationEvaluatorTest#shouldRejectTwoTargetParametersOfTheSameKind |
| AuthorizationSnapshotTest#shouldCoverTargetCreatedLater | B07-C23 | AuthorizationSnapshotTest#shouldCoverEveryTarget |
| TokenCleanupJobTest#deletesExpiredTokens | B07-C24 | none: one-line @ScheduledJob delegation, cleanup logic in PasswordSetupServiceTest |
| FreeGroupAuthorizationIntegrationTest#delegatedInviterDoesNotSeeOwnersInvitee | B08-P1 | FreeGroupViewServiceTest#leavesOutNonInvitable; FreeGroupControllerTest#returnsCandidatesToDelegatedInviter |
| FreeGroupAuthorizationIntegrationTest#ownerOnly (Rename) | B08-P1 | FreeGroupControllerTest RenameGroupTests #shouldRenameGroupAndReturn204, #shouldReturn403WhenNotOwner; FreeGroupRelationshipSourceTest#shouldNotGrantGroupOwnershipToMembersAndInvitees |
| FreeGroupAuthorizationIntegrationTest#ownerOnly (Delete) | B08-P1 | FreeGroupControllerTest DeleteGroupTests #shouldDeleteGroupAndReturn204, #shouldReturn403WhenNotOwner |
| FreeGroupAuthorizationIntegrationTest#ownerOnly (AddOwner) | B08-P1 | FreeGroupControllerTest AddOwnerTests #shouldReturn204WhenAddingOwner, #shouldReturn403WhenNotOwner |
| FreeGroupAuthorizationIntegrationTest#ownerOnly (RemoveOwner) | B08-P1 | FreeGroupControllerTest RemoveOwnerTests #shouldReturn204WhenReturningOwnerToMembers, #shouldReturn403WhenNotOwner |
| FreeGroupAuthorizationIntegrationTest#memberRejected (RemoveOwner) | B08-P1 | FreeGroupControllerTest RemoveOwnerTests#shouldReturn403WhenNotOwner |
| FreeGroupAuthorizationIntegrationTest#ownerAllowedOutsiderRejected | B08-P1 | FreeGroupControllerTest#shouldInviteMemberAndReturn204, #shouldRefuseMemberWithoutInvitations |
| FreeGroupAuthorizationIntegrationTest#memberRejected (Invite) | B08-P1 | FreeGroupControllerTest#shouldRefuseMemberWithoutInvitations |
| FreeGroupAuthorizationIntegrationTest#ownerOnly (CancelInvitation) | B08-P1 | FreeGroupControllerTest#shouldCancelInvitationWithoutReasonAndReturn204, #shouldReturn403WhenCallerIsNotOwner |
| FreeGroupAuthorizationIntegrationTest#ownerOrSelf | B08-P1 | FreeGroupControllerTest RemoveMemberTests; FreeGroupManagementServiceTest#shouldRemoveMemberAndSave, #shouldLetMemberRemoveThemselves, #shouldThrowWhenNotOwner |
| FreeGroupAuthorizationIntegrationTest#ownerAndMemberOnly | B08-P1 | FreeGroupViewServiceTest#ownerSeesGroup, #memberSeesGroup, #outsiderIsRefused |
| FreeGroupAuthorizationIntegrationTest#ownerTemplates | B08-P1 | FreeGroupControllerTest#shouldReturnOwnerAffordancesForGroupOwner, #shouldNotExposeSelfRemoveGroupMemberForOwner |
| FreeGroupAuthorizationIntegrationTest#memberTemplates | B08-P1 | FreeGroupControllerTest#shouldNotReturnOwnerAffordancesForNonOwnerMember, #shouldExposeSelfRemoveGroupMemberAffordanceForMember |
| FreeGroupAuthorizationIntegrationTest#pendingInvitations | B08-P1 | FreeGroupDetailHalParityTest#pendingInvitationsForOwner; FreeGroupControllerTest#shouldNotShowPendingInvitationsToMemberWithoutInvitations |
| GroupDelegationIntegrationTest#ownerCannotEditOutsider | B08-P2 | FreeGroupRelationshipSourceTest#shouldGrantOwnerOverEachMember; GuardianEditsMinorApiTest#guardianSeesUnrelatedMinorWithoutEditAction; PATCH 403 without grant in GroupDelegationIntegrationTest#ownerLosesPermissionWhenMemberLeaves |
| GroupDelegationIntegrationTest#memberCannotEditOtherMember | B08-P2 | FreeGroupRelationshipSourceTest#shouldNotGrantMembers |
| GroupDelegationIntegrationTest#ownerOfPlainGroupCannotEditMember | B08-P2 | FreeGroupRelationshipSourceTest#shouldGrantNothingWhenNothingDelegated |
| GroupDelegationIntegrationTest#formerOwnerLosesPermission | B08-P2 | FreeGroupRelationshipSourceTest#shouldGrantNothingToRemovedOwner |
| GroupDelegationIntegrationTest#memberCannotInviteWithoutDelegation | B08-P3 | FreeGroupControllerTest#shouldRefuseMemberWithoutInvitations, #shouldNotOfferInviteMemberToMemberWithoutInvitations; FreeGroupRelationshipSourceTest#shouldNotGrantInvitationsToMemberWithoutDelegation |
| GroupDelegationIntegrationTest#memberCancelsOwnInvitation | B08-P3 | FreeGroupControllerTest#shouldListOnlyOwnPendingInvitationsToMember, #shouldLetMemberHoldingInvitationsCancel; FreeGroupViewServiceTest#ownerSeesAll, #inviterSeesOwnOnly; FreeGroupTest#shouldLetInviterCancelOwnInvitation |
| GroupDelegationIntegrationTest#founderCreatesDelegatingGroupThroughApi | B08-P3 | FreeGroupControllerTest#shouldPassDelegatedAuthorities, #shouldShowDelegatedAuthorities; FreeGroupPersistenceTest#shouldPersistDelegatedAuthorities |
| GroupDelegationIntegrationTest#invitationShowsDelegatedAuthorities | B08-P4 | FreeGroupManagementServiceTest#shouldReturnFlatListOfPendingInvitations (assertions added); FreeGroupControllerTest#shouldShowDelegatedAuthoritiesOnInvitation |
| GroupDelegationIntegrationTest#ownerManagesRegistrationsOfMembers | B08-P5 | FreeGroupRelationshipSourceTest#shouldGrantRegistrationManagementOverMembersOnly (added) |
| GroupDelegationIntegrationTest#trainerCannotEditTrainee | B08-P6 | TrainingGroupRelationshipSourceTest#shouldGrantRegistrationOverTraineesOfTrainedGroupsOnly (assertion added) |
| FreeGroupCreationIntegrationTest#shouldCreateFreeGroupAndReturn201 | B08-P7 | FreeGroupControllerTest#shouldCreateGroupAndReturn201; FreeGroupManagementServiceTest#shouldCreateGroupAndSaveIt; FreeGroupPersistenceTest#shouldSaveAndRetrieveGroup |
| TrainingGroupCreationIntegrationTest#shouldCreateTrainingGroupAndReturn201 | B08-P7 | TrainingGroupControllerTest#shouldCreateTrainingGroupAndReturn201; ImportMemberUsualConsequencesTest#importedMemberIsAssignedToAgeMatchingTrainingGroup |
| MemberSuspendedEventIntegrationTest#shouldPublishCancelledEventWithCorrectFields | B08-P8 | MemberSuspendedEventIntegrationTest#shouldCancelPendingInvitation; FreeGroupManagementServiceTest#shouldCancelAllPendingInvitationsOfMember |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (CreateGroupTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (ListGroupsTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (GetGroupTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (AddOwnerTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (RemoveOwnerTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (InviteMemberTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (AcceptInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (RejectInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (CancelInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn401WhenUnauthenticated (GetPendingInvitationsTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (CreateGroupTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (ListGroupsTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (RenameGroupTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (DeleteGroupTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (RemoveMemberTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (AddOwnerTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (InviteMemberTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (AcceptInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (RejectInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (CancelInvitationTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (GetPendingInvitationsTests) | B08-C1 | FreeGroupControllerTest AccessMatrix#shouldReturn403WhenNoMemberProfile (row) |
| TrainingGroupControllerTest#shouldReturn401WhenUnauthenticated (CreateTrainingGroupTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| TrainingGroupControllerTest#shouldReturn401WhenUnauthenticated (ListTrainingGroupsTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| TrainingGroupControllerTest#shouldReturn401WhenUnauthenticated (GetTrainingGroupTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn401WhenUnauthenticated (row) |
| TrainingGroupControllerTest#shouldReturn403WhenMissingTrainingAuthority (CreateTrainingGroupTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn403WhenMissingTrainingAuthority (row) |
| TrainingGroupControllerTest#shouldReturn403WhenMissingTrainingAuthority (UpdateTrainingGroupTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn403WhenMissingTrainingAuthority (row) |
| TrainingGroupControllerTest#shouldReturn403WhenMissingTrainingAuthority (AddTrainerTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn403WhenMissingTrainingAuthority (row) |
| TrainingGroupControllerTest#shouldReturn403WhenMissingTrainingAuthority (RemoveTrainerTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn403WhenMissingTrainingAuthority (row) |
| TrainingGroupControllerTest#shouldReturn403WhenMissingTrainingAuthority (DeleteTrainingGroupTests) | B08-C1 | TrainingGroupControllerTest AccessMatrix#shouldReturn403WhenMissingTrainingAuthority (row) |
| FreeGroupControllerTest#shouldReturn403WhenNoMemberProfile (GetGroupTests) | B08-P9 | FreeGroupControllerTest#shouldReturn403WhenNotOwnerNorMember, #shouldPassNullViewerForCallerWithoutProfile; FreeGroupViewServiceTest#userWithoutProfileIsRefused |
| FreeGroupControllerTest#shouldReturn403WhenNotAllowedToInvite | B08-P9 | FreeGroupControllerTest#shouldRefuseMemberWithoutInvitations |
| FreeGroupControllerTest#shouldNotIncludeCancelAffordanceForNonOwner | B08-C2 | FreeGroupControllerTest#shouldNotShowPendingInvitationsToMemberWithoutInvitations |
| FreeGroupControllerTest#shouldNotOfferTemplateForSoleOwner | B08-P10 | FreeGroupDetailHalParityTest#singleOwnerHasNoRemoval |
| FreeGroupControllerTest#shouldIncludeCancelAffordanceOnPendingInvitationsForOwner | B08-P10 | FreeGroupDetailHalParityTest#pendingInvitationsForOwner; FreeGroupControllerTest#cancelInvitationOffersReason |
| FreeGroupControllerTest#shouldRejectPromotionOfNonMember | B08-P10 | FreeGroupControllerTest#shouldReturn409WhenPromotingNonMemberToOwner, #shouldAddOwner |
| TrainingGroupControllerTest#shouldReturnCollectionWhenAuthorized | B08-P11 | TrainingGroupControllerTest#shouldReturnAllGroupsTheViewPortLists |
| TrainingGroupControllerTest#shouldReturnGroupDetailsForGroupMember | B08-P11 | TrainingGroupControllerTest#shouldReturnReducedDetails |
| TrainingGroupControllerTest#shouldOfferAddTrainerToMembersManageWithTrainingAuthority | B08-P11 | TrainingGroupControllerTest#shouldExposeMemberOptionsLinkOnTemplates |
| TrainingGroupDetailHalParityTest#limitedResponseForGroupMember | B08-P11 | TrainingGroupDetailHalParityTest#limitedResponseForGuardian |
| FreeGroupControllerTest#shouldReturnPendingInvitations | B08-C4 | FreeGroupControllerTest#shouldShowInviterAndOwnerNames |
| FreeGroupPersistenceTest#shouldPersistAuditMetadataAfterSave | B08-P12 | FreeGroupPersistenceTest#shouldSaveAndRetrieveGroup (createdAt assertion added) |
| TrainingGroupPersistenceTest#shouldPersistAuditMetadataAfterSave | B08-P12 | TrainingGroupPersistenceTest#shouldSaveAndRetrieveTrainingGroup (createdAt assertion added) |
| TrainingGroupPersistenceTest#shouldPreserveAgeRangeThroughRoundTrip | B08-P12 | TrainingGroupPersistenceTest#shouldSaveAndRetrieveTrainingGroup |
| FreeGroupManagementServiceTest#shouldThrowWhenRemovingLastOwner | B08-P13 | FreeGroupTest#shouldThrowWhenReturningLastOwner |
| FreeGroupManagementServiceTest#shouldThrowWhenWrongMemberAccepts | B08-P13 | FreeGroupTest#shouldThrowWhenNonInvitedMemberAccepts |
| FreeGroupManagementServiceTest#shouldThrowWhenWrongMemberRejects | B08-P13 | FreeGroupTest#shouldThrowWhenNonInvitedMemberRejects |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (GetGroupMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (RenameGroupMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (DeleteGroupMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (AddOwnerMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (ReturnOwnerToMembersMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (RemoveMemberMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (InviteMemberMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (AcceptInvitationMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (RejectInvitationMethod) | B08-C8 | FreeGroupManagementServiceTest#shouldThrowWhenGroupNotFound (parameterized, row) |
| FreeGroupRelationshipSourceTest#shouldDropMemberRemovedByOwner | B08-P14 | FreeGroupRelationshipSourceTest#shouldDropMemberWhoLeft |
| FreeGroupRelationshipSourceTest#shouldUniteWithGrantsOfOtherSources | B08-C10 | AuthorizationSnapshotTest#shouldUniteGrantsOfSeveralSources |
| TrainingGroupTest#shouldMatchAtMinAgeBoundary | B08-P15 | TrainingGroupsTest#placesByAgeReachedInTodaysYear; AgeRangeTest#shouldCountAgeByBirthYear (row 2017-12-31) |
| TrainingGroupTest#shouldCreateWithTrainerAsOwnerOnlyAndEmptyMembers | B08-P15 | TrainingGroupTest#shouldCreateGroupWithCorrectProperties |
| TrainingGroupTest#shouldAddTrainer | B08-P15 | TrainingGroupTest#shouldAddTrainerAsOwnerOnlyNotAsMember |
| TrainingGroupErrorTypesTest#boundFieldIsRequestProperty | B08-C11 | TrainingGroupControllerTest#shouldExposeMemberOptionsLinkOnTemplates |
| TrainingGroupErrorTypesTest#trainersIsRequestProperty | B08-C11 | TrainingGroupControllerTest#shouldExposeMemberOptionsLinkOnTemplates |
| FreeGroupErrorTypesTest#boundFieldsAreRequestProperties | B08-C11 | FreeGroupControllerTest#shouldExposeMemberIdOptionsLinkOnOwnerAndInviteTemplates |
| DelegatedAuthoritiesTest#administratorAuthoritiesAreNotDelegatable | B08-C12 | FreeGroupTest#shouldNotListAdministratorAuthoritiesAsDelegatable (moved) |
| DelegatedAuthoritiesTest#absentMeansNothingDelegated | B08-C12 | FreeGroupControllerTest#shouldDelegateNothingWhenOmitted |
| DelegatedAuthoritiesTest#roundTrips | B08-C12 | FreeGroupControllerTest#shouldPassDelegatedAuthorities, #shouldShowDelegatedAuthorities |
| FreeGroupTest#shouldDelegateNothingByDefault | B08-P16 | FreeGroupTest#shouldDelegateWhatWasChosenAtCreation (row nothing) |
| FreeGroupTest#shouldDelegateNothingWithEmptySet | B08-P16 | FreeGroupTest#shouldDelegateWhatWasChosenAtCreation (row nothing) |
| FreeGroupTest#shouldThrowWhenRemovingOwner | B08-P16 | FreeGroupTest#shouldNotLetOwnerUseLeavePath |
| FreeGroupTest#shouldThrowWhenRemovingMemberNotInGroup | B08-P16 | FreeGroupTest#shouldRejectLeavingWhenNotAMember |
| FreeGroupTest#shouldRemoveOneOfMultipleMembers | B08-P16 | FreeGroupTest#shouldLetMemberLeaveThemselves (size assertion added) |
| FreeGroupTest#shouldReturnTrueForOwner | B08-P16 | FreeGroupTest#shouldCreateGroupWithNameAndCreator |
| FreeGroupTest#shouldReturnTrueForMember | B08-P16 | FreeGroupTest#shouldAddMemberWhenInvitedMemberAccepts |
| AgeRangeTest#shouldReturnFalseWhenOtherIsEntirelyBelow | B08-P17 | AgeRangeTest#shouldReturnFalseForStrictlyAdjacentRanges |
| AgeRangeTest#shouldReturnFalseWhenOtherIsEntirelyAbove | B08-P17 | AgeRangeTest#shouldReturnFalseForStrictlyAdjacentRanges |
| InvitationApplicationTimeTest#stampsCreatedAtFromApplicationClock | B08-C13 | FreeGroupTest InvitationApplicationTime#stampsCreatedAtFromApplicationClock (moved) |
| InvitationApplicationTimeTest#stampsCancelledAtFromApplicationClock | B08-C13 | FreeGroupTest InvitationApplicationTime#stampsCancelledAtFromApplicationClock (moved) |
| IcalTokenControllerTest#noExistingToken_returnsFullUrl | B09-P1 | IcalTokenControllerTest#post_returnsFullUrlWithRawToken (merged) |
| IcalTokenControllerTest#existingToken_regeneratesAndInvalidatesOldToken | B09-P1 | CalendarFeedTokenTest#shouldInvalidateOldToken + CalendarFeedTokenRepositoryTest#shouldUpdateTokenOnRegenerate + IcalTokenServiceTest#shouldRotateExistingToken (new hash matches the returned token) |
| IcalTokenControllerTest#tokenExists_maskedUrlDoesNotExposeRawToken | B09-P1 | IcalTokenControllerTest#tokenExists_returnsMaskedUrlAndLastSetAt (merged) |
| IcalFeedControllerTest#response_includesCacheControlHeader | B09-P2 | IcalFeedControllerWebMvcTest#response_includesCacheControlHeader (moved) |
| IcalFeedControllerTest#emptySchedule_returns200WithEmptyCalendar | B09-P2 | ICalendarRendererTest#shouldRenderEmptyCalendar + IcalFeedServiceTest#shouldReturnEmptyListWhenMemberHasNoInvolvement |
| IcalFeedControllerTest#scheduleWindow_usesInjectedClock | B09-P2 | IcalFeedServiceTest#shouldUseConfiguredWindowOffsets |
| IcalFeedControllerTest#invalidToken_returns401 | B09-P2 | IcalTokenAuthenticationFilterTest#invalidToken_returns401 + IcalFeedControllerTest#invalidToken_withTextHtmlAccept_returns401 |
| GuardianAccountAccessIntegrationTest#deniedUnrelatedMinor (MemberGuardian) | B09-P3 | LegalGuardianGroupRelationshipSourceTest#shouldNotGrantOverOtherMinors (FINANCE_VIEW added) + MemberAccountControllerTest 403 for non-owner (account, transactions) and #memberDetailHasNoAccountLinkWithoutFinanceManage |
| GuardianAccountAccessIntegrationTest#losesAccess (MemberGuardian) | B09-P3 | LegalGuardianGroupRelationshipSourceTest#shouldGrantNothingOverMinorWhoLeft + MemberAccountControllerTest 403 for non-owner (account, transactions, #shouldReturn403ForNonOwnerOfTransaction added) |
| GuardianAccountAccessIntegrationTest#deniedUnrelatedMinor (ExtGuardian) | B09-P3 | LegalGuardianGroupRelationshipSourceTest#shouldNotGrantOverOtherMinors (FINANCE_VIEW added) + MemberAccountControllerTest 403 for non-owner (account, transactions) and #memberDetailHasNoAccountLinkWithoutFinanceManage |
| GuardianAccountAccessIntegrationTest#losesAccess (ExtGuardian) | B09-P3 | LegalGuardianGroupRelationshipSourceTest#shouldGrantNothingOverMinorWhoLeft + MemberAccountControllerTest 403 for non-owner (account, transactions, #shouldReturn403ForNonOwnerOfTransaction added) |
| CalendarEventSyncIntegrationTest#publishWithoutDeadlineCreatesOneEventDateItem | B09-P4 | CalendarEventSyncServiceTest#shouldCreateOnlyEventDateItemWhenNoDeadline |
| CalendarEventSyncIntegrationTest#publishWithDeadlineCreatesTwoItems | B09-P4 | CalendarEventSyncServiceTest#shouldCreateBothItemsWhenEventHasDeadline |
| CalendarEventSyncIntegrationTest#updateToAddDeadlineCreatesTwoItems | B09-P4 | CalendarEventSyncServiceTest#shouldCreateDeadlineItemWhenDeadlineIsAdded |
| CalendarEventSyncIntegrationTest#updateToClearDeadlineRemovesDeadlineItem | B09-P4 | CalendarEventSyncServiceTest#shouldDeleteDeadlineItemWhenDeadlineIsCleared |
| CalendarEventSyncIntegrationTest#renameEventUpdatesBothItemLabels | B09-P4 | CalendarEventSyncServiceTest#shouldUpdateBothItemLabelsWhenEventIsRenamed |
| CalendarEventSyncIntegrationTest#cancelEventWithTwoItemsRemovesBoth | B09-P4 | CalendarEventSyncServiceTest#shouldDeleteBothItemsWhenBothExist |
| AccountOwnerAccessIntegrationTest#memberIsDeniedOtherAccount | B09-P5 | MemberAccountControllerTest 403 for non-owner (account, transactions, #shouldReturn403ForNonOwnerOfTransaction added) |
| AccountOwnerAccessIntegrationTest#financeManagerReadsAnyAccount | B09-P5 | MemberAccountControllerTest#shouldReturn200ForFinanceManager + reverse affordance tests for FINANCE:MANAGE on list and detail |
| NegativeBalanceNotificationScenarioTest#notifiedOnlyOnCrossing | B09-P6 | NegativeBalanceHandlerTest#doesNotNotify (row -30,-50 added) |
| AccountRootLinkProcessorTest#linksToFirstViewableAccount | B09-P7 | MemberAccountControllerTest#rootLinksToFirstViewableAccount (added) |
| AccountRootLinkProcessorTest#noViewableAccountMeansNoLink | B09-P7 | MemberAccountControllerTest#rootHasNoAccountLinkWithoutMemberProfile |
| AccountMemberLinkContributorTest#absentOnOwnProfile | B09-P7 | MemberAccountControllerTest#memberDetailHasNoAccountLinkOnOwnProfile (added) |
| AccountMemberLinkContributorTest#absentOnUnrelatedProfile | B09-P7 | MemberAccountControllerTest#memberDetailHasNoAccountLinkWithoutFinanceManage (grant over another member added) |
| AccountMemberLinkContributorTest#presentForFinanceManager | B09-P7 | MemberAccountControllerTest#memberDetailContainsAccountLinkForFinanceManager |
| AccountMemberLinkContributorTest#presentForFinanceViewHolder | B09-P7 | MemberAccountControllerTest#memberDetailContainsAccountLinkForFinanceViewHolder (added) |
| CalendarItemIdJacksonTest#shouldSerializeCalendarItemIdAsUuidString | B09-C1 | none: mixin not used by the REST contract (id rendering asserted by CalendarControllerTest#shouldGetManualCalendarItem) |
| CalendarItemIdJacksonTest#shouldDeserializeCalendarItemIdFromUuidString | B09-C1 | none: mixin not used by the REST contract (id rendering asserted by CalendarControllerTest#shouldGetManualCalendarItem) |
| MemberAccountRepositoryTest#shouldPreventDoubleReversalAtDomainLevel | B09-P8 | MemberAccountTest#reverseOfAlreadyReversedTransactionThrows |
| CalendarRepositoryAdapterTest#shouldConvertManualCalendarItemToMementoSaveAndConvertBack | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindManualCalendarItem |
| CalendarRepositoryAdapterTest#shouldConvertEventCalendarItemToMementoSaveAndConvertBack | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindEventCalendarItem |
| CalendarRepositoryAdapterTest#shouldFindByIdAndReturnManualCalendarItem | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindManualCalendarItem |
| CalendarRepositoryAdapterTest#shouldReturnEmptyWhenCalendarItemNotFound | B09-C2 | CalendarJdbcRepositoryTest#shouldReturnEmptyWhenCalendarItemNotFound |
| CalendarRepositoryAdapterTest#shouldDelegateToTemplateWithDateRangeCriteriaWhenNoRestrictions | B09-C2 | CalendarJdbcRepositoryTest#shouldFindItemsWithinDateRange |
| CalendarRepositoryAdapterTest#shouldFilterLoadedItemsInMemory | B09-C2 | CalendarJdbcRepositoryTest#shouldReturnOnlyEventDateItemsLinkedToGivenEventIds (item of an unrelated event added) |
| CalendarRepositoryAdapterTest#shouldRestrictQueryToDateRange | B09-C2 | CalendarJdbcRepositoryTest#shouldFindItemsWithinDateRange + boundary and overlap cases |
| CalendarRepositoryAdapterTest#shouldReturnEmptyListWhenNoResults | B09-C2 | CalendarJdbcRepositoryTest#shouldReturnEmptyListWhenNoItemsInRange |
| CalendarRepositoryAdapterTest#shouldApplyDefaultSortWhenSortIsUnsorted | B09-C2 | CalendarJdbcRepositoryTest#shouldSortByStartDateAndNameWhenUnsorted (added) |
| CalendarRepositoryAdapterTest#shouldAppendNameTiebreakerToRequestedSort | B09-C2 | CalendarJdbcRepositoryTest#shouldSortResultsByStartDateAndName |
| CalendarRepositoryAdapterTest#shouldDelegateToTemplateWithEventIdCriteria | B09-C2 | CalendarJdbcRepositoryTest#shouldFindCalendarItemByEventIdAsList |
| CalendarRepositoryAdapterTest#shouldReturnEmptyListWhenNoCalendarItemLinkedToEvent | B09-C2 | CalendarJdbcRepositoryTest#shouldReturnEmptyListWhenNoCalendarItemLinkedToEvent |
| CalendarRepositoryAdapterTest#mementoKindColumnMapsManualCorrectly | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindManualCalendarItem |
| CalendarRepositoryAdapterTest#mementoKindColumnMapsEventDateCorrectly | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindEventCalendarItem |
| CalendarRepositoryAdapterTest#mementoKindColumnMapsEventRegistrationDateCorrectly | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindRegistrationDeadlineCalendarItem |
| CalendarRepositoryAdapterTest#shouldConvertRegistrationDeadlineItemToMementoSaveAndConvertBack | B09-C2 | CalendarJdbcRepositoryTest#shouldSaveAndFindRegistrationDeadlineCalendarItem |
| CalendarRepositoryAdapterTest#shouldDeleteCalendarItemById | B09-C2 | CalendarJdbcRepositoryTest#shouldDeleteCalendarItem |
| ICalendarRendererTest#shouldEscapeComma | B09-C3 | ICalendarRendererTest#shouldEscapeSpecialCharactersInSummary |
| ICalendarRendererTest#shouldEscapeSemicolon | B09-C3 | ICalendarRendererTest#shouldEscapeSpecialCharactersInSummary |
| ICalendarRendererTest#shouldEscapeBackslash | B09-C3 | ICalendarRendererTest#shouldEscapeBackslashInTextFields |
| CalendarItemTest#shouldCreateManualCalendarItemWithAllFields | B09-C4 | ManualCalendarItemTest#shouldCreateManualItemWithAllFields |
| CalendarItemTest#shouldCreateCalendarItemWithSameStartAndEndDate | B09-C4 | ManualCalendarItemTest#shouldCreateManualItemWithAllFields |
| CalendarItemTest#shouldIdentifyManualCalendarItem | B09-C4 | ManualCalendarItemTest#shouldCreateManualItemWithAllFields |
| CalendarItemTest#shouldCreateMultiDayCalendarItem | B09-C4 | ManualCalendarItemTest#shouldCreateMultiDayItem (moved) |
| CalendarItemTest#shouldCreateCalendarItemWithNullDescription | B09-C4 | ManualCalendarItemTest#shouldCreateItemWithNullDescription (moved) |
| CalendarItemTest#shouldFailWhenNameIsNull | B09-C4 | ManualCalendarItemTest#shouldFailWhenNameIsNull |
| CalendarItemTest#shouldStillRejectMissingName | B09-C4 | ManualCalendarItemTest#shouldFailWhenNameIsNull |
| CalendarItemTest#shouldFailWhenNameIsBlank | B09-C4 | ManualCalendarItemTest#shouldFailWhenNameIsBlank |
| CalendarItemTest#shouldStillRejectMissingStartDate | B09-C4 | ManualCalendarItemTest#shouldFailWhenStartDateIsNull |
| CalendarItemTest#shouldFailWhenStartDateIsNull | B09-C4 | ManualCalendarItemTest#shouldFailWhenStartDateIsNull |
| CalendarItemTest#shouldStillRejectMissingEndDate | B09-C4 | ManualCalendarItemTest#shouldFailWhenEndDateIsNull |
| CalendarItemTest#shouldFailWhenEndDateIsNull | B09-C4 | ManualCalendarItemTest#shouldFailWhenEndDateIsNull |
| CalendarItemTest#shouldStillRejectEndDateBeforeStartDate | B09-C4 | ManualCalendarItemTest#shouldFailWhenEndDateBeforeStartDate |
| CalendarItemTest#shouldFailWhenEndDateIsBeforeStartDate | B09-C4 | ManualCalendarItemTest#shouldFailWhenEndDateBeforeStartDate |
| CalendarItemTest#shouldUpdateManualCalendarItemWithValidData | B09-C4 | ManualCalendarItemTest#shouldMutateFieldsOnUpdate |
| CalendarItemTest#shouldUpdateManualCalendarItemToSingleDay | B09-C4 | ManualCalendarItemTest#shouldMutateFieldsOnUpdate |
| CalendarItemTest#shouldFailToUpdateEventCalendarItem | B09-C4 | EventCalendarItemTest#shouldThrowCalendarItemReadOnlyException (message assertion added) |
| CalendarItemTest#shouldStillThrowForEventLinkedItems | B09-C4 | EventCalendarItemTest#shouldThrowCalendarItemReadOnlyException (message assertion added) |
| CalendarItemTest#shouldThrowForEventCalendarItem | B09-C4 | EventCalendarItemTest#shouldThrowCalendarItemReadOnlyException (message assertion added) |
| CalendarItemTest#shouldFailToUpdateWithNullName | B09-C4 | ManualCalendarItemTest#shouldFailUpdateWhenNameIsNull |
| CalendarItemTest#shouldFailToUpdateWithBlankName | B09-C4 | ManualCalendarItemTest#shouldFailUpdateWhenNameIsBlank (moved) |
| CalendarItemTest#shouldUpdateManualCalendarItemWithNullDescription | B09-C4 | ManualCalendarItemTest#shouldClearDescriptionOnUpdateWithNull (moved) |
| CalendarItemTest#shouldClearExistingDescriptionWhenUpdateCommandHasNullDescription | B09-C4 | ManualCalendarItemTest#shouldClearDescriptionOnUpdateWithNull (moved) |
| CalendarItemTest#shouldFailToUpdateWithNullStartDate | B09-C4 | ManualCalendarItemTest#shouldFailUpdateWhenStartDateIsNull (moved) |
| CalendarItemTest#shouldFailToUpdateWithNullEndDate | B09-C4 | ManualCalendarItemTest#shouldFailUpdateWhenEndDateIsNull (moved) |
| CalendarItemTest#shouldFailToUpdateWithEndDateBeforeStartDate | B09-C4 | ManualCalendarItemTest#shouldFailUpdateWhenEndDateBeforeStartDate (moved) |
| CalendarItemTest#shouldSynchronizeEventCalendarItem | B09-C4 | EventCalendarItemTest#shouldUpdateEventDateItemFromEventFields |
| CalendarItemTest#shouldSynchronizeWithWebsiteUrl | B09-C4 | EventCalendarItemTest#shouldUpdateEventDateItemFromEventFields |
| CalendarItemTest#shouldFailSynchronizationWhenNameIsBlank | B09-C4 | EventCalendarItemTest#shouldFailWhenNameIsBlankDuringSync |
| CalendarItemTest#shouldSynchronizeWithNullLocation | B09-C4 | EventCalendarItemTest#shouldJoinDescription (row null location) |
| CalendarItemTest#nullLocationOrganizerOnly | B09-C4 | EventCalendarItemTest#shouldJoinDescription (row null location) |
| CalendarItemTest#shouldSynchronizeWithBlankLocation | B09-C4 | EventCalendarItemTest#shouldJoinDescription (row blank location added) |
| CalendarItemTest#shouldFailSynchronizationWhenEventDateIsNull | B09-C4 | EventCalendarItemTest#shouldFailWhenEventDateIsNullDuringSync (moved) |
| CalendarItemTest#shouldNotThrowForManualCalendarItem | B09-C4 | none: a manual item has nothing to guard; ManualCalendarItemTest#shouldReturnNormally |
| CalendarItemTest#shouldIdentifyEventCalendarItem | B09-C4 | EventCalendarItemTest#shouldCreateEventLinkedItemWithEventData |
| CalendarItemTest#locationAndOrganizerJoined | B09-C4 | EventCalendarItemTest#shouldJoinDescription (same row) |
| CalendarItemTest#locationOrganizerAndWebsiteUrl | B09-C4 | EventCalendarItemTest#shouldJoinDescription (same row) |
| CalendarItemTest#nullLocationNullOrganizerWithUrl | B09-C4 | EventCalendarItemTest#shouldJoinDescription (same row) |
| CalendarItemTest#allNullReturnsNull | B09-C4 | EventCalendarItemTest#shouldJoinDescription (same row) |
| CalendarItemTest#blankInputsReturnNull | B09-C4 | EventCalendarItemTest#shouldJoinDescription (same row) |
| CalendarItemTest#parametrizedCases | B09-C4 | EventCalendarItemTest#shouldJoinDescription (moved) |
| CalendarEventSyncServiceTest#shouldCreateCalendarItemWithoutWebsiteUrl | B09-C5 | EventCalendarItemTest#shouldJoinDescription + sync and create paths in CalendarEventSyncServiceTest |
| CalendarEventSyncServiceTest#shouldCreateCalendarItemWithOrganizerOnlyWhenEventHasNoLocation | B09-C5 | EventCalendarItemTest#shouldJoinDescription + sync and create paths in CalendarEventSyncServiceTest |
| CalendarEventSyncServiceTest#shouldCreateCalendarItemWithNullDescriptionWhenAllFieldsMissing | B09-C5 | EventCalendarItemTest#shouldJoinDescription + sync and create paths in CalendarEventSyncServiceTest |
| CalendarEventSyncServiceTest#shouldUpdateCalendarItemWithoutWebsiteUrl | B09-C5 | EventCalendarItemTest#shouldJoinDescription + sync and create paths in CalendarEventSyncServiceTest |
| CalendarEventSyncServiceTest#shouldUpdateCalendarItemWithOrganizerOnlyWhenEventLocationBecomesNull | B09-C5 | EventCalendarItemTest#shouldJoinDescription + sync and create paths in CalendarEventSyncServiceTest |
| EventsEventListenerTest#shouldDelegateToServiceWhenEventIsPublished | B09-C6 | none: one-line delegation; wiring shown by the 3 kept CalendarEventSyncIntegrationTest tests |
| EventsEventListenerTest#shouldDelegateToServiceWhenEventIsUpdated | B09-C6 | none: one-line delegation; wiring shown by the 3 kept CalendarEventSyncIntegrationTest tests |
| EventsEventListenerTest#shouldDelegateToServiceWithNullWebsiteUrl | B09-C6 | none: one-line delegation; wiring shown by the 3 kept CalendarEventSyncIntegrationTest tests |
| EventsEventListenerTest#shouldDelegateToServiceWhenEventIsCancelled | B09-C6 | none: one-line delegation; wiring shown by the 3 kept CalendarEventSyncIntegrationTest tests |
| IcalTokenAuthenticationProviderTest#validToken_returnsAuthenticatedToken | B09-C7 | IcalTokenAuthenticationFilterTest#validToken_authenticatesAndProceedsToChain |
| IcalTokenAuthenticationProviderTest#invalidToken_throwsBadCredentials | B09-C7 | IcalTokenAuthenticationFilterTest#invalidToken_returns401 |
| IcalTokenAuthenticationProviderTest#supportsIcalTokenAuthenticationToken | B09-C7 | IcalTokenAuthenticationFilterTest#validToken_authenticatesAndProceedsToChain (through ProviderManager) |
| IcalTokenAuthenticationProviderTest#doesNotSupportOtherTokenTypes | B09-C7 | none: supports() one-liner |
| IcalTokenAuthenticationFilterTest#unknownToken_returns401 | B09-C7 | IcalTokenAuthenticationFilterTest#invalidToken_returns401 |
| CalendarItemIdTest#shouldCreateCalendarItemIdFromValidUuid | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldCreateCalendarItemIdFromUuidString | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldGenerateNewCalendarItemIdWithRandomUuid | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldBeEqualWhenUuidsAreSame | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldNotBeEqualWhenUuidsAreDifferent | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldBeEqualToItself | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| CalendarItemIdTest#shouldNotBeEqualToNull | B09-C8 | none: compiler-generated record behaviour and one-line factories |
| FinanceModuleStructureTest#financeModuleIsDetected | B09-C9 | none: a violation fails ModuleStructureVerificationTest#verifiesModuleStructure |
| FinanceModuleStructureTest#financeModuleHasApplicationNamedInterface | B09-C9 | none: a violation fails ModuleStructureVerificationTest#verifiesModuleStructure |
| FinanceModuleStructureTest#noCircularDependencies | B09-C9 | ModuleStructureVerificationTest#verifiesModuleStructure |
| ChargeServiceTest#chargeMembershipFeeChargesCorrectAccount | B09-C10 | ChargeServiceTest#chargeMembershipFeeSavesAccount |
| ChargeServiceTest#chargeMembershipFeeUsesCurrentDate | B09-C10 | ChargeServiceTest#chargeMembershipFeeUsesClockDate |
| ChargeServiceTest#chargeMembershipFeeUsesCorrectNote | B09-C10 | ChargeServiceTest#chargeMembershipFeeUsesClockDate |
| IcalFeedServiceTest#shouldSkipEventsNotFoundInRepository | B09-C11 | none: skipping is done by EventDataProvider, the service has no such branch |
| IcalFeedServiceTest#shouldReturnParticipantEntriesWhenRegistered | B09-C11 | IcalFeedServiceTest#shouldHandleBothRolesWithoutDuplication |
| IcalFeedServiceTest#shouldReturnCoordinatorEntryWhenMemberIsCoordinator | B09-C11 | IcalFeedServiceTest#shouldHandleBothRolesWithoutDuplication |
| CalendarControllerTest#shouldIncludeIcalTokenLink | B09-C12 | CalendarControllerTest#shouldIncludeIcalTokenLinkForPlainMember |
| MemberAccountControllerTest#shouldReturn409WhenTransactionAlreadyReversed | B09-C13 | MemberAccountControllerTest#alreadyReversedNamesMemberAndAmount (detail assertion added) |
| MemberAccountControllerTest#shouldSupportSortingByOccurredAt | B09-C14 | MemberAccountControllerTest#shouldPassRequestedSortToQuery (rewritten, parameterized) |
| MemberAccountControllerTest#shouldSupportSortingByAmountDesc | B09-C14 | MemberAccountControllerTest#shouldPassRequestedSortToQuery (rewritten, parameterized) |
| NotificationsRootLinkTest$Configured#linksSettings | B10-P1 | NotificationFeedControllerTest#rootLinksFeed (settings href and no notifications link added) |
| NotificationsRootLinkTest$NotConfigured#linksSettings | B10-P1 | NotificationFeedControllerTest#rootLinksFeed (the link does not depend on VAPID keys) |
| CapacityReachedListenerModuleTest#guardianGetsCopy | B10-P2 | NotificationServiceTest#storesCopiesForGuardians |
| NotificationTemplatesTest#everyHandlerHasAllTemplates | B10-P3 | moved to com.klabis.notifications.application.NotificationTemplatesTest#everyHandlerHasAllTemplates |
| NotificationTemplatesTest#registryMatchesSpecTable | B10-P3 | moved to com.klabis.notifications.application.NotificationTemplatesTest#registryMatchesSpecTable |
| CapacityReachedTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| GroupChangesTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| GroupInvitationsTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| NegativeBalanceTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| RegistrationsByOthersTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| TrainingGroupPlacementTemplatesTest#templatesExist | B10-P4 | NotificationTemplatesTest#everyHandlerHasAllTemplates |
| NegativeBalanceMapperTest#metadata | B10-C2 | NotificationTemplatesTest#registryMatchesSpecTable; NotificationRepositoryTest#roundTripNegativeBalance |
| NegativeBalanceMapperTest#templateVariables | B10-C2 | NegativeBalanceTemplatesTest (feed and e-mail texts) |
| NegativeBalanceMapperTest#roundTrip | B10-C2 | NotificationRepositoryTest#roundTripNegativeBalance (added) |
| NotificationFeedServiceTest#rendersForFeed | B10-C3 | NotificationRenderingTest#rendersFeed; none for the one-line delegation |
| NegativeBalanceLinkBuilderTest#link | B10-C4 | NotificationLinkPathsTest#account (guardian copy folded in) |
| NotificationLinkTest#relativePath | B10-C5 | none: framework behaviour |
| NotificationSettingsPostprocessorTest#failsWithoutContext | B10-C6 | none: unreachable through the REST API |
| NotificationControllerTest#neverQueriesOtherUsers | B10-C7 | NotificationControllerTest#returnsOwnDevices |
| NotificationPreferencesControllerTest#formerGuardianIsForbidden | B10-P5 | NotificationPreferencesControllerTest#forbidsSomeoneElse; LegalGuardianGroupRelationshipSourceTest#shouldGrantNothingOverMinorWhoLeft (NOTIFICATIONS_MANAGE_SETTINGS assertion added) |
| GroupChangesListenerTest#automatic | B10-C8 | GroupChangesHandlerTest#cancellationRecipients (row automatic cancel notifies all owners) |
| GroupInvitationsListenerTest#automaticCancellation | B10-C8 | GroupInvitationsHandlerTest#automaticCancelNotifiesNobody |
| NegativeBalanceListenerTest#doesNotNotify | B10-C8 | NegativeBalanceHandlerTest#doesNotNotify (row -10,-50) |
| CapacityReachedHandlerTest#metadata | B10-C10 | NotificationTemplatesTest#registryMatchesSpecTable |
| NegativeBalanceHandlerTest#metadata | B10-C10 | NotificationTemplatesTest#registryMatchesSpecTable |
| TrainingGroupPlacementHandlerTest#metadata | B10-C10 | NotificationTemplatesTest#registryMatchesSpecTable |
| NotificationMessageFactoryTest#dropsApiPrefix | B10-C11 | NotificationRenderingTest#rendersFeed |
| NotificationDeliveryServiceTest$Email#unknownType | B10-C12 | NotificationDeliveryServiceTest#unknownType (per channel) |
| NotificationDeliveryServiceTest$Push#unknownType | B10-C12 | NotificationDeliveryServiceTest#unknownType (per channel) |
| NotificationDeliveryServiceTest$Email#missingNotification | B10-C12 | NotificationDeliveryServiceTest#missingNotification (per channel) |
| NotificationDeliveryServiceTest$Push#missingNotification | B10-C12 | NotificationDeliveryServiceTest#missingNotification (per channel) |
| NotificationDeliveryServiceTest$Email#failingLookup | B10-C12 | NotificationDeliveryServiceTest#failingLookup (per channel) |
| NotificationDeliveryServiceTest$Push#failingLookup | B10-C12 | NotificationDeliveryServiceTest#failingLookup (per channel) |
| CapacityReachedServiceTest#accommodation | B10-C12 | CapacityReachedServiceTest#notifiesCoordinators (per kind) |
| NotificationControllerTest#registerRequiresAuthentication | B10-C12 | NotificationControllerTest#requiresAuthentication (row POST device) |
| NotificationControllerTest#testNotificationRequiresAuthentication | B10-C12 | NotificationControllerTest#requiresAuthentication (row POST test notification) |
| NotificationControllerTest#removeRequiresAuthentication | B10-C12 | NotificationControllerTest#requiresAuthentication (row DELETE device) |
| NotificationControllerTest#rejectsTooLongValues | B10-C12 | NotificationControllerTest#rejectsInvalidDevice (rows ... too long, field key added) |
| NotificationControllerTest#rejectsMissingFields | B10-C12 | NotificationControllerTest#rejectsInvalidDevice (rows ... missing and empty object, field key added) |
| EventLoggingTests#shouldLogWhenEventPersistedToOutbox | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogEventDetailsWhenPersisted | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogWhenEventPublishedToListener | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogListenerExecutionDetails | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogWhenEventMarkedComplete | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogSuccessfulProcessingOutcome | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldIncludeMDCValuesInLogs | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldUseConsistentLogFormat | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| EventLoggingTests#shouldLogEventLifecycleInChronologicalOrder | B11-C1 | none: framework behaviour tested on a test-only domain (the `[trace=` log marker is knowingly left unchecked) |
| ModularEventsTest#shouldPublishOrderCreatedEventWhenOrderCreated | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldPublishEventToRegistryWhenOrderCreated | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldVerifyEventPayloadInRegistryContainsCorrectData | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldProcessOrderToPaymentSuccessfully | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldNotRollbackOrderWhenHandlerFails | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldExecuteEventHandlerAsynchronously | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldMarkEventIncompleteWhenHandlerFails | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldMarkEventsCompletedAfterSuccessfulProcessing | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldLeaveEventsIncompleteAfterFailedProcessing | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldDeleteOldCompletedEventsDuringCleanup | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldPreserveIncompleteEventsDuringCleanup | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldPreserveRecentCompletedEventsDuringCleanup | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldPreserveFailedEventsForRetry | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldIdentifyStaleIncompleteEventsForRepublish | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldHaveIncompleteEventPublicationsAvailableForManualRetry | B11-C1 | none: framework behaviour tested on a test-only domain |
| ModularEventsTest#shouldPreserveEventPublicationOrderForRetry | B11-C1 | none: framework behaviour tested on a test-only domain |
| EventPublishingIntegrationTest#shouldPublishUserCreatedEventToOutbox | B11-C2 | UserTest#shouldPublishUserCreatedEvent; UserJdbcRepositoryTest#shouldSaveUserWithPendingActivationStatus |
| EventPublishingIntegrationTest#shouldNotPublishEventsForActiveUsers | B11-C2 | UserJdbcRepositoryTest#shouldSaveNewUser and #shouldReadBackActiveUser |
| SyncSchedulerTest$FullPass#skipsTerminallyFailedRecord | B11-C3 | SyncRecordJdbcRepositoryTest#returnsRecordsStillToBeAttempted (added); SynchronizationServiceFailureHandlingIntegrationTest#repeatedFailure_retryingThenFailed |
| SyncHistoryRetentionJobTest#removesOnlyExpiredAttempts | B11-P1 | SyncHistoryRetentionJobUnitTest#deletesAttemptsOlderThanRetention (added); SyncAttemptJdbcRepositoryTest#deletesOnlyExpiredAttempts |
| SyncHistoryRetentionJobTest#propagatesFailure | B11-P1 | SyncHistoryRetentionJobUnitTest#propagatesFailure (added) |
| SynchronizationServicePullAndEnrollNoAdapterIntegrationTest#pullAndEnroll_noAdapterRegistered_refused | B11-P2 | SynchronizationServiceNoAdapterIntegrationTest#pullAndEnrollRejectedWithNoAdapter |
| SynchronizationServiceIntegrationTest#passAfterInwardWriteResolvesWithoutConflict | B11-P3 | SynchronizationServiceIntegrationTest#unchangedPairWritesNothing; #firstPassAdoptsExternal |
| SynchronizationServiceIntegrationTest#conflictClearsWhenBothSidesAgree | B11-P3 | SyncSchedulerTest#reComparesEveryActiveRecordIncludingConflicted |
| SynchronizationServiceIntegrationTest$SupportedResolutions#writesNeitherSideOffersOnlyAcceptDivergence | B11-C6 | SynchronizationServiceIntegrationTest#offersResolutionsByCapabilities (row) |
| SynchronizationServiceIntegrationTest$SupportedResolutions#writesLocalAddsInward | B11-C6 | SynchronizationServiceIntegrationTest#offersResolutionsByCapabilities (row) |
| SynchronizationServiceIntegrationTest$SupportedResolutions#writesExternalAddsOutward | B11-C6 | SynchronizationServiceIntegrationTest#offersResolutionsByCapabilities (row) |
| SynchronizationServiceIntegrationTest$SupportedResolutions#bidirectionalOffersEveryDirection | B11-C6 | SynchronizationServiceIntegrationTest#offersResolutionsByCapabilities (row) |
| SynchronizationServiceInAttemptRetryIntegrationTest#wrappedIoExceptionAttemptedThreeTimes | B11-P4 | SyncFailurePolicyTest row "wrapped IOException"; wiring in the remaining retry tests |
| SynchronizationServiceInAttemptRetryIntegrationTest#dependencyNotReadyFailureAttemptedOnce | B11-P4 | SyncFailurePolicyTest row "dependency not ready"; wiring in the remaining retry tests |
| SynchronizationServiceFailureHandlingIntegrationTest#zeroAfterSuccess | B11-P5 | SynchronizationServiceFailureHandlingIntegrationTest#countsFailuresThenResetsOnSuccess |
| SyncRecordJdbcRepositoryTest$FindAllActive#returnsEveryNonRetiredRecord | B11-C5 | moved to SyncRecordJdbcRepositoryTest$PairingOf#activeBesideRetired; findAllActive now tested by #returnsRecordsStillToBeAttempted (added) |
| SyncScheduleRepositoryAdapterTest#readModifyWriteApplyLosesConcurrentColumn | B11-C7 | none: tested a test-local copy of removed code |
| SyncScheduleRepositoryAdapterTest#repeatedAppliesPersistAcrossCalls | B11-P6 | SyncScheduleRepositoryAdapterTest#secondDirtySinceDoesNotMoveExistingMarker |
| SyncAttemptJdbcRepositoryTest#holdsNoProjections | B11-C9 | SyncAttemptJdbcRepositoryTest#shouldRoundTripHashes (rewritten) |
| SynchronizationControllerTest$SynchronizeNow#requiresAuthority | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#requiresAuthority (row) |
| SynchronizationControllerTest$SynchronizeNow#returns404WhenNotEnrolled | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404WhenNotEnrolled (row) |
| SynchronizationControllerTest$SynchronizeNow#returns404ForUnknownEntityType | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404ForUnknownEntityType (row) |
| SynchronizationControllerTest$AcknowledgeSyncConflict#requiresAuthority | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#requiresAuthority (row) |
| SynchronizationControllerTest$AcknowledgeSyncConflict#returns404WhenNotEnrolled | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404WhenNotEnrolled (row) |
| SynchronizationControllerTest$AcknowledgeSyncConflict#returns404ForUnknownEntityType | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404ForUnknownEntityType (row) |
| SynchronizationControllerTest$ResolveSyncConflict#requiresAuthority | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#requiresAuthority (row) |
| SynchronizationControllerTest$ResolveSyncConflict#returns404WhenNotEnrolled | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404WhenNotEnrolled (row) |
| SynchronizationControllerTest$ResolveSyncConflict#returns404ForUnknownEntityType | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404ForUnknownEntityType (row) |
| SynchronizationControllerTest$ResetSyncRecord#requiresAuthority | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#requiresAuthority (row) |
| SynchronizationControllerTest$ResetSyncRecord#returns404WhenNotEnrolled | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404WhenNotEnrolled (row) |
| SynchronizationControllerTest$ResetSyncRecord#returns404ForUnknownEntityType | B11-C10 | SynchronizationControllerTest$EveryStateChangingOperation#returns404ForUnknownEntityType (row) |
| OrisClubKeyControllerTest$GetClubKeyState#withoutSystemAdministratorAuthority_returns403 | B11-C10 | OrisClubKeyControllerTest#withoutSystemAdministratorAuthority_returns403 (row, checks no port interaction) |
| OrisClubKeyControllerTest$SetClubKey#withoutSystemAdministratorAuthority_returns403 | B11-C10 | OrisClubKeyControllerTest#withoutSystemAdministratorAuthority_returns403 (row, checks no port interaction) |
| OrisClubKeyControllerTest$ClearClubKey#withoutSystemAdministratorAuthority_returns403 | B11-C10 | OrisClubKeyControllerTest#withoutSystemAdministratorAuthority_returns403 (row, checks no port interaction) |
| SynchronizationControllerTest$GetSyncState#isOpenToAnyAuthenticatedCaller | B11-P7 | SynchronizationControllerTest#noAttemptsLinkForPlainUser |
| SynchronizationControllerTest#returnsResolveAffordanceWhenAcknowledged | B11-P7 | SynchronizationControllerTest#resolveAffordanceCarriesResolutionInlineOptions (acknowledgeSyncConflict doesNotExist added) |
| SyncAttemptsControllerTest#invalidEntityTypeQueryIsBadRequest | B11-P8 | SyncAttemptsControllerTest#rejectsInvalidFilterValues (title assertion added) |
| OrisClubKeyControllerTest$ClearClubKey#noKeyHeld_stillSucceeds | B11-P9 | OrisClubKeyControllerTest#keyHeld_isDiscarded |
| SyncProjectionCodecTest#hash_fieldOrderInSourceIrrelevant_hashesEqually | B11-C12 | SyncProjectionCodecTest#hash_equalProjections_hashEqually |
| SyncProjectionCodecTest#hash_nullRepresentationNormalized_hashesEqually | B11-C12 | SyncProjectionCodecTest#hash_equalProjections_hashEqually |
| SyncPropertiesTest$Overrides#appliesOverrides | B11-C13 | none: framework behaviour |
| SyncProjectionFieldsServiceTest#delegatesToReader | B11-C14 | none: one-line delegation |
| ModuleStructureVerificationTest#printsModuleStructure | B11-C15 | none: no assertion; ModuleDocumentationTests generates the documentation |
| MemberListAccessIntegrationTest#regularCallerIsForcedToActive | B12-P1 | MemberViewServiceTest#regularCallerIsRestricted; MemberFilterTest#regularViewerIsForcedToActive; MemberRepositoryTest#shouldReturnOnlyMembersMatchingFilter (status ACTIVE row) |
| MemberListAccessIntegrationTest#managerGetsRequestedStatus | B12-P1 | MemberViewServiceTest#managerGetsRequestedFilter; MemberFilterTest#managerKeepsRequestedStatus; MemberRepositoryTest#shouldReturnOnlyMembersMatchingFilter (status INACTIVE row); MemberListFilterApiTest#requestedStatusReachesService |
| CurrentUserIntegrationTest#shouldInjectCurrentUserDataWithMemberIdInController | B12-P2 | MemberSuspendResumeApiTest (commands compared with the caller user id); FreeGroupControllerTest (createGroup called with the caller member id) |
| CurrentUserIntegrationTest#shouldInjectCurrentUserDataWithoutMemberIdInController | B12-P2 | FreeGroupControllerTest#shouldPassNullViewerForCallerWithoutProfile |
| CurrentUserIntegrationTest#shouldInjectMemberIdViaActingMember | B12-P2 | FreeGroupControllerTest (createGroup called with the caller member id) |
| CurrentUserIntegrationTest#shouldReturn403WhenActingMemberHasNoMemberProfile | B12-P2 | FreeGroupControllerTest$AccessMatrix#shouldReturn403WhenNoMemberProfile |
| MemberLegalGuardianGroupLinksApiTest#addsGuardiansLinkForTheMinorThemself | B12-P3 | MemberLegalGuardianGroupLinksApiTest#addsGuardiansLinkForAdmin; LegalGuardianGroupServiceTest#minorLists |
| MemberLegalGuardianGroupLinksApiTest#addsNoGuardiansLinkForOthers | B12-P3 | renamed to MemberLegalGuardianGroupLinksApiTest#addsNoGuardiansLinkWhenListingIsNotAllowed (same input and assertion) |
| MemberDetailApiTest#memberDetailShouldNotIncludeIcalTokenLink | B12-C3 | none: only the calendar list adds the link |
| MemberActivationContactVerifierTest#matchesTrimmedAndCaseInsensitively | B12-P4 | MemberTest#matchesOwnEmail; LegalGuardianTest#isActivationContactMatchesOwnEmail |
| MemberActivationContactVerifierTest#rejectsOtherAddress | B12-P4 | MemberTest#rejectsOtherAddress |
| MemberActivationContactVerifierTest#rejectsMinor | B12-P4 | MemberTest#rejectsMinor |
| MemberActivationContactVerifierTest#rejectsForeignAddressOfLegalGuardian | B12-P4 | LegalGuardianTest#isActivationContactMatchesOwnEmail |
| MinorAgeOutJobTest#shouldDelegateToPort | B12-P5 | none: one-line delegation |
| MinorAgeOutJobTest#shouldRunOnTimeAdvanced | B12-P5 | none: one-line delegation |
| MemberDiscoveryTriggerTest#shouldDelegateToPort | B12-P5 | none: one-line delegation |
| GuardianSuspendedListenerTest#shouldRemoveSuspendedMemberFromGuardians | B12-P5 | MemberSuspensionGuardianInvariantIntegrationTest#suspensionRemovesGuardianFromGroupWithAnotherGuardian |
| MinorAgedOutListenerTest#shouldRemoveMinorThroughGroupPort | B12-P5 | MemberSuspensionGuardianInvariantIntegrationTest#agedOutMinorLeavesLegalGuardianGroup (added) |
| BirthNumberAuditServiceTest#appendsAccess | B12-P6 | none: one-line delegation |
| MemberSynchronizationTest#returnsSourceProjection | B12-P6 | none: one-line delegation; reading covered by OrisMemberSourceAdapterTest#mapsMatchingEntryIntoProjection |
| MemberSynchronizationTest#propagatesNotFound | B12-P6 | none: one-line delegation; OrisMemberSourceAdapterTest#throwsWhenNoEntryMatches |
| LegalGuardiansImplTest#wardsOfDelegatesToGroups | B12-P6 | none: one-line delegation |
| TrainerLicenseTest#shouldCreateForEveryLevel | B12-P8 | none: generated record accessors and equality |
| RefereeLicenseTest#shouldCreateForEveryLevel | B12-P8 | none: generated record accessors and equality |
| NationalityTest#shouldCreateValidAlpha2Nationality | B12-P8 | none: generated record accessors and equality |
| NationalityTest#shouldWrapCountry | B12-P8 | none: generated record accessors and equality |
| CountryTest#shouldBeEqualAfterNormalization | B12-P8 | none: generated record accessors and equality |
| MemberTest#shouldAllowSettingBirthNumberOnCzechMember | B12-C5 | MemberTest#updateWithoutUpdatedByPublishesNoEvent |
| MemberCompletenessTest#neverMissesGuardian | B12-P9 | MemberCompletenessTest#complete |
| MemberImportFromOrisTest#doesNotFlagCompleteAdultAsIncomplete | B12-P10 | MemberImportFromOrisTest#createsCompleteMemberWhenDataIsComplete (isDataIncomplete added) |
| MemberFeeSummaryControllerTest#GetFeeSummaryTests.shouldReturn403WhenAccessingOtherMember | B13-C1 | MemberFeeSummaryControllerTest#shouldReturn403WithoutChoiceRight (row fee-summary, no authority) |
| MemberFeeSummaryControllerTest#GetFeeHistoryTests.shouldReturn403WhenAccessingOtherMember | B13-C1 | MemberFeeSummaryControllerTest#shouldReturn403WithoutChoiceRight (row fee-history, no authority) |
| MemberFeeSummaryControllerTest#shouldReturn403ToMembersReadHolder | B13-C1 | MemberFeeSummaryControllerTest#shouldReturn403WithoutChoiceRight (row fee-history, MEMBERS_READ) |
| MemberFeeSummaryControllerTest#shouldReturn403ToMembersManageHolderForSummary | B13-C1 | MemberFeeSummaryControllerTest#shouldReturn403WithoutChoiceRight (row fee-summary, MEMBERS_MANAGE) |
| MemberFeeSummaryControllerTest#shouldReturn403ToMembersManageHolderForHistory | B13-C1 | MemberFeeSummaryControllerTest#shouldReturn403WithoutChoiceRight (row fee-history, MEMBERS_MANAGE) |
| MemberFeeChoiceControllerTest#ChooseLevelTests.shouldReturn403WhenOtherMember | B13-C1 | MemberFeeChoiceControllerTest#shouldReturn403ForAnotherMember (row choose, no authority; verifyNoInteractions added) |
| MemberFeeChoiceControllerTest#ChooseLevelTests.shouldReturn403WhenManagerActsAsOtherMember | B13-C1 | MemberFeeChoiceControllerTest#shouldReturn403ForAnotherMember (row choose, FINANCE_MANAGE) |
| MemberFeeChoiceControllerTest#RemoveChoiceTests.shouldReturn403WhenOtherMember | B13-C1 | MemberFeeChoiceControllerTest#shouldReturn403ForAnotherMember (row withdraw, no authority; verifyNoInteractions added) |
| MemberFeeChoiceControllerTest#RemoveChoiceTests.shouldReturn403WhenManagerActsAsOtherMember | B13-C1 | MemberFeeChoiceControllerTest#shouldReturn403ForAnotherMember (row withdraw, FINANCE_MANAGE) |
| MemberFeeHistoryServiceTest#shouldReturnYearlyFeeFromSnapshot | B13-P1 | MemberFeeHistoryServiceTest#shouldKeepPastPriceWhenLaterGroupOfSameTypeChanged |
| TimeTravelRootLinkAbsenceTest#shouldNotCreateTimeTravelBean | B14-C1 | TimeTravelServiceTest#withoutProfileNoTimeTravelBeanExists (added) |
| ScheduledJobControllerTest#ListJobs.shouldRejectNonAdministrator | B14-C2 | ScheduledJobControllerTest#shouldRejectNonAdministrator (parameterized row) |
| ScheduledJobControllerTest#GetJob.shouldRejectNonAdministrator | B14-C2 | ScheduledJobControllerTest#shouldRejectNonAdministrator (parameterized row) |
| ScheduledJobControllerTest#RunJob.shouldRejectNonAdministrator | B14-C2 | ScheduledJobControllerTest#shouldRejectNonAdministrator (parameterized row) |
| TimeTravelControllerTest#Advance.shouldRejectNonAdministrator | B14-C2 | TimeTravelControllerTest#shouldRejectNonAdministrator (parameterized row) |
| TimeTravelControllerTest#Reset.shouldRejectNonAdministrator | B14-C2 | TimeTravelControllerTest#shouldRejectNonAdministrator (parameterized row) |
| TagControllerTest#ListTags.shouldRejectUnauthenticated | B14-C2 | TagControllerTest#shouldRejectUnauthenticated (parameterized row) |
| TagControllerTest#TagOptions.shouldRejectUnauthenticated | B14-C2 | TagControllerTest#shouldRejectUnauthenticated (parameterized row) |
| TagControllerTest#AssignedTags.shouldRejectUnauthenticated | B14-C2 | TagControllerTest#shouldRejectUnauthenticated (parameterized row) |
| ScheduledJobExecutorTest#hasNoLastRunBeforeTheJobRuns | B14-C4 | ScheduledJobsServiceTest#listsJobs |
| GroupApplicationTimeTest#groupMembershipFactoryStampsJoinedAtFromApplicationClock | B14-C5 | GroupApplicationTimeTest#stampsJoinedAtFromApplicationClock |
| MemberGroupTest#shouldSetJoinedAtTimestamp | B14-C5 | GroupApplicationTimeTest#stampsJoinedAtFromApplicationClock |
| MemberGroupTest#shouldReturnTrueForMember | B14-C6 | MemberGroupTest#shouldAddNewMember |
| MemberGroupTest#CreateMethod.shouldRejectBlankName | B14-C7 | MemberGroupTest$CreateMethod#shouldRejectMissingName (row) |
| MemberGroupTest#CreateMethod.shouldRejectNullName | B14-C7 | MemberGroupTest$CreateMethod#shouldRejectMissingName (row) |
| MemberGroupTest#RenameMethod.shouldRejectBlankName | B14-C7 | MemberGroupTest$RenameMethod#shouldRejectMissingName (row) |
| MemberGroupTest#RenameMethod.shouldRejectNullName | B14-C7 | MemberGroupTest$RenameMethod#shouldRejectMissingName (row) |
| MemberGroupTest#AddOwnerMethod.shouldRejectNullMemberId | B14-C7 | MemberGroupTest#shouldRejectNullMemberId (parameterized row) |
| MemberGroupTest#RemoveOwnerMethod.shouldRejectNullMemberId | B14-C7 | MemberGroupTest#shouldRejectNullMemberId (parameterized row) |
| MemberGroupTest#AddMemberMethod.shouldRejectNullMemberId | B14-C7 | MemberGroupTest#shouldRejectNullMemberId (parameterized row) |
| MemberGroupTest#RemoveMemberMethod.shouldRejectNullMemberId | B14-C7 | MemberGroupTest#shouldRejectNullMemberId (parameterized row) |
| MemberGroupTest#shouldSupportOtherMemberIdType | B14-C8 | none: generic typing is checked by the compiler |
| TaggingServiceTest#shouldReturnObjectsTaggedWithAny | B14-C9 | none: one-line delegation |
| TaggingServiceTest#shouldListTags | B14-C9 | none: one-line delegation |
| TaggingServiceTest#shouldDetachAll | B14-C9 | none: one-line delegation |

## Findings not carried out

| Test | Finding id | Reason |
|---|---|---|
| EventManagementServiceTest#hidesDraft | B02-P7 | the named replacement calls `getEvent`; this is the only test that `getEventDetail` hides a draft from a viewer who may not see drafts |
| EventControllerTest#shouldReturn400ForInvalidField, rows negative category fee object and unknown siUsage | B03-C5 | field key not added: both inputs fail JSON binding and the 400 response has no fieldErrors (asserted as absent); the fee row is refused for its object shape, not for being negative, which #shouldReturnFieldErrorForRefusedCategoryFeeOnCreate covers |
| EventJdbcRepositoryTest#shouldEnforceUniqueConstraintOnEventIdAndMemberId | B05-C1 | test kept unchanged: the stale-save replacement fails because the second save succeeds; EventMemento#copyAuditMetadata does not copy the version, so events have no optimistic locking (production change needed) |
