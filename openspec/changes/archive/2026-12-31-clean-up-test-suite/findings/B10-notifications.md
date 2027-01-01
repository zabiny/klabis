# B10: notifications

Line numbers are those of the reviewed version and may drift; the method name decides.

## B10-P1

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationsRootLinkTest.java#Configured.linksSettings (l.33); #NotConfigured.linksSettings (l.56)
- **asserts:** The API root carries a `settings` link to /api/notifications and no `notifications` link.
- **problem:** Two extra @WebMvcTest contexts (two distinct @TestPropertySource sets) for a behaviour that does not depend on VAPID keys; both tests assert the same thing. WebMvc (2 own contexts) -> WebMvc (shared context).
- **target:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationFeedControllerTest.java#rootLinksFeed (l.316-324)
- **action:** split (move the `_links.settings.href` assertion, plus `_links.notifications` doesNotExist if still wanted, into rootLinksFeed; delete the class)
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/restapi/NotificationController.java NotificationsRootPostprocessor adds `settings` unconditionally, no VapidProperties involved; rootLinksFeed already GETs /api in the shared NotificationsWebMvcTest context.

## B10-P2

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/types/CapacityReachedListenerModuleTest.java#guardianGetsCopy (l.96)
- **asserts:** A minor coordinator's guardian gets a stored copy of the capacity notification.
- **problem:** @KlabisModuleTest re-asserting the guardian-copy rule of NotificationService; wiring of the listener is already proven by #coordinatorGetsNotification. Module test -> Mockito unit (already exists).
- **target:** backend/src/test/java/com/klabis/notifications/application/NotificationServiceTest.java#storesCopiesForGuardians (l.56)
- **action:** remove (duplicate of NotificationServiceTest#storesCopiesForGuardians: minor addressee, recipients = addressee + each guardian)
- **why:** backend/src/main/java/com/klabis/notifications/application/NotificationService.java#notify decides it for every notification type; the module test mocks Members and LegalGuardians too, so it adds no cross-module behaviour. Copy of CapacityReachedNotification fields is covered by CapacityReachedHandlerTest#copyForGuardian.

## B10-P3

- **test:** backend/src/test/java/com/klabis/notifications/NotificationTemplatesTest.java#everyHandlerHasAllTemplates (l.27), #registryMatchesSpecTable (l.37)
- **asserts:** The registered notification types are exactly the six of the spec with their categories, and each has all six templates.
- **problem:** Boots a @KlabisModuleTest with extraIncludes members and sync (its own context) to read a list of handler beans. @KlabisModuleTest -> minimal @SpringJUnitConfig.
- **target:** new backend/src/test/java/com/klabis/notifications/application/NotificationTemplatesTest.java with @SpringJUnitConfig({NotificationsConfiguration.class, NotificationTypes.class})
- **action:** move
- **why:** All six handlers are @Bean methods of backend/src/main/java/com/klabis/notifications/application/NotificationsConfiguration.java and NotificationTypes only collects them; no other module takes part. A handler registered outside that configuration would be missed, so this relies on the convention staying.
- **note:** Do together with B10-P4, C2, C10, which depend on it.

## B10-P4

- **test:** backend/src/test/java/com/klabis/notifications/application/CapacityReachedTemplatesTest.java#templatesExist (l.123); backend/src/test/java/com/klabis/notifications/application/GroupChangesTemplatesTest.java#templatesExist (l.229); backend/src/test/java/com/klabis/notifications/application/GroupInvitationsTemplatesTest.java#templatesExist (l.129); backend/src/test/java/com/klabis/notifications/application/NegativeBalanceTemplatesTest.java#templatesExist (l.138); backend/src/test/java/com/klabis/notifications/application/RegistrationsByOthersTemplatesTest.java#templatesExist (l.138); backend/src/test/java/com/klabis/notifications/application/TrainingGroupPlacementTemplatesTest.java#templatesExist (l.157)
- **asserts:** All six templates of one notification type exist.
- **problem:** Six copies of the generic loop over all registered types.
- **target:** backend/src/test/java/com/klabis/notifications/NotificationTemplatesTest.java#everyHandlerHasAllTemplates (same level after B10-P3)
- **action:** remove (duplicate of NotificationTemplatesTest#everyHandlerHasAllTemplates; apply together with B10-P3, otherwise the replacement is at a higher layer)
- **why:** Both call backend/src/main/java/com/klabis/notifications/infrastructure/rendering/NotificationRenderer.java#missingTemplates(handler.type()); the generic test also covers future types.

## B10-C1

- **test:** backend/src/test/java/com/klabis/notifications/application/{CapacityReached,GroupChanges,GroupInvitations,NegativeBalance,RegistrationsByOthers,TrainingGroupPlacement}TemplatesTest.java (all classes); backend/src/test/java/com/klabis/notifications/application/NotificationRenderingTest.java; backend/src/test/java/com/klabis/notifications/application/NotificationEmailTest.java
- **asserts:** Real templates render the expected texts and links.
- **problem:** Each class declares its own @SpringJUnitConfig with a different @Import set and mock set, so up to eight Spring contexts are built for one rendering stack (testing guide: a new context needs a reason).
- **target:** new shared meta-annotation/config in backend/src/test/java/com/klabis/notifications/application/ (all mappers, link builders, NotificationsConfiguration, NotificationRendering, NotificationRenderer, ThymeleafTemplateRenderer; @MockitoBean Members and LegalGuardians)
- **action:** rewrite (one shared context for the six *TemplatesTest classes and NotificationEmailTest; NotificationRenderingTest keeps its test-type config)
- **why:** The imports differ only by which mapper/link builder/handler of the same module is loaded; the mocks needed are the two foreign ports.

## B10-C2

- **test:** backend/src/test/java/com/klabis/notifications/application/NegativeBalanceMapperTest.java#metadata (l.24), #templateVariables (l.31), #roundTrip (l.42)
- **asserts:** The mapper reports its type, exposes balance/account to templates and restores a notification from its attributes.
- **problem:** Dedicated test of an internal mapper. It is also the only attribute round-trip of any real notification subtype: NotificationRepositoryTest round-trips only TestNotification, so the other five mappers have none.
- **target:** backend/src/test/java/com/klabis/notifications/infrastructure/jdbc/NotificationRepositoryTest.java (parameterized round-trip over the real subtypes) and backend/src/test/java/com/klabis/notifications/application/NegativeBalanceTemplatesTest.java
- **action:** split: first add a NegativeBalance round-trip with -50.5 to NotificationRepositoryTest, then remove the class (templateVariables is covered by NegativeBalanceTemplatesTest#feed/#email, the type key by NotificationTemplatesTest#registryMatchesSpecTable)
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/jdbc/NotificationRepositoryAdapter.java save/restore runs attributesOf/restore for real, including JSON serialisation that the mapper test skips.

## B10-C3

- **test:** backend/src/test/java/com/klabis/notifications/application/NotificationDeliveryServiceTest.java (38 methods); backend/src/test/java/com/klabis/notifications/application/NotificationFeedServiceTest.java#rendersForFeed (l.166)
- **asserts:** Delivery composes e-mail/push from rendered texts; renderForFeed returns the FEED rendering.
- **problem:** Both mock NotificationRendering, a concrete class of the module under test. #rendersForFeed only checks a one-line delegation against its own stub.
- **target:** same classes, with real NotificationRendering over a mocked NotificationTemplateRendering (@SecondaryPort); backend/src/test/java/com/klabis/notifications/application/NotificationRenderingTest.java#rendersFeed
- **action:** rewrite (DeliveryService); remove #rendersForFeed (NotificationRenderingTest#rendersFeed covers the rendering; the delegation itself needs no test)
- **why:** backend/src/main/java/com/klabis/notifications/application/NotificationRendering.java is a @Component, not a port; backend/src/main/java/com/klabis/notifications/application/NotificationTemplateRendering.java is the boundary. NotificationFeedService#renderForFeed is one line.

## B10-C4

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/rendering/NotificationLinkPathsTest.java (6 tests, l.38-90); backend/src/test/java/com/klabis/notifications/infrastructure/rendering/NegativeBalanceLinkBuilderTest.java#link (l.22)
- **asserts:** Each link builder produces the path of the matching controller mapping; guardians' negative-balance copy links to the child's account.
- **problem:** LinkPathsTest mocks domain entities (all notification subtypes, incl. stubbing getters); NegativeBalanceLinkBuilderTest is a second dedicated test of one internal builder for the same href.
- **target:** backend/src/test/java/com/klabis/notifications/infrastructure/rendering/NotificationLinkPathsTest.java
- **action:** rewrite (build notifications with the domain handlers/public constructors; fold the guardian-copy case into #account and remove NegativeBalanceLinkBuilderTest)
- **why:** NegativeBalanceLinkBuilder#link uses only accountId, preserved by copyFor (backend/src/main/java/com/klabis/notifications/domain/NegativeBalanceNotification.java). The paths contract test itself is worth keeping: template tests compare only literals, not the API constants.

## B10-C5

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/rendering/NotificationLinkTest.java#relativePath (l.14)
- **asserts:** Spring HATEOAS linkTo(methodOn(..)) outside a request yields a relative path.
- **problem:** Tests framework behaviour; no production code in the delivery path uses linkTo any more.
- **target:** none
- **action:** remove (no replacement: framework behaviour)
- **why:** All backend/src/main/java/com/klabis/notifications/infrastructure/rendering/*LinkBuilder.java build hrefs with Link.of("/api/..."); grep finds no linkTo in rendering or application.

## B10-C6

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationSettingsPostprocessorTest.java#failsWithoutContext (l.14)
- **asserts:** The settings postprocessor throws when HalResponseContext has no SettingsState.
- **problem:** Separate postprocessor unit test (testing-webmvc.md: do not write them) of a defensive guard the only controller can never trigger.
- **target:** none
- **action:** remove (no replacement: unreachable through the REST API)
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/restapi/NotificationController.java#getNotificationSettings always sets SettingsState before returning.

## B10-C7

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationControllerTest.java#neverQueriesOtherUsers (l.90)
- **asserts:** The settings are requested for the current user only.
- **problem:** `devices` size 0 is just the @BeforeEach stub; the only real check, settingsOf(current user), is already made by #returnsOwnDevices.
- **target:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationControllerTest.java#returnsOwnDevices (l.65)
- **action:** remove (duplicate of #returnsOwnDevices: verify(settingsPort).settingsOf(eq(currentUser)) with the same USER_ID)
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/restapi/NotificationController.java#getNotificationSettings passes @ActingUser to the port; there is no request input that could select another user.

## B10-P5

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationPreferencesControllerTest.java#formerGuardianIsForbidden (l.287)
- **asserts:** PUT preferences of a member over whom the caller holds no grant is 403.
- **problem:** The slice cannot tell a former guardian from any user without a grant (testing guide: relationship rules live in *RelationshipSource tests).
- **target:** backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationPreferencesControllerTest.java#forbidsSomeoneElse (l.189) / #guardianMayNotChangeStranger (l.273); backend/src/test/java/com/klabis/members/legalguardiangroup/infrastructure/LegalGuardianGroupRelationshipSourceTest.java
- **action:** remove (duplicate of #forbidsSomeoneElse: same grant shape, no grant over the target)
- **why:** @WithKlabisMockUser emulates the grant; the test has no targetGrants, so nothing about a former child reaches production code. Confirm the relationship source test covers the grant ending before removing.

## B10-C8

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/types/GroupChangesListenerTest.java#automatic (l.53); backend/src/test/java/com/klabis/notifications/infrastructure/types/GroupInvitationsListenerTest.java#automaticCancellation (l.55); backend/src/test/java/com/klabis/notifications/infrastructure/types/NegativeBalanceListenerTest.java#doesNotNotify (l.43)
- **asserts:** Listener passes on nothing extra for automatic cancellation / non-crossing balance.
- **problem:** Listener tests repeat handler rules with the real handler; the argument wiring is already proven by the sibling positive test.
- **target:** backend/src/test/java/com/klabis/notifications/domain/GroupChangesHandlerTest.java#cancellationRecipients row 'automatic cancel notifies all owners'; backend/src/test/java/com/klabis/notifications/domain/GroupInvitationsHandlerTest.java#automaticCancelNotifiesNobody; backend/src/test/java/com/klabis/notifications/domain/NegativeBalanceHandlerTest.java#doesNotNotify row -10,-50
- **action:** remove (duplicates of the named handler tests, same inputs; siblings #cancelled / #notifies keep the event-to-handler mapping)
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/types/*Listener.java pass actor/balances straight through; the selection is in the domain handlers.

## B10-C10

- **test:** backend/src/test/java/com/klabis/notifications/domain/CapacityReachedHandlerTest.java#metadata (l.66); backend/src/test/java/com/klabis/notifications/domain/NegativeBalanceHandlerTest.java#metadata (l.53); backend/src/test/java/com/klabis/notifications/domain/TrainingGroupPlacementHandlerTest.java#metadata (l.152)
- **asserts:** A handler returns its constant type key.
- **problem:** Tests a constant getter, already asserted for every type together with the category.
- **target:** backend/src/test/java/com/klabis/notifications/NotificationTemplatesTest.java#registryMatchesSpecTable (same level after B10-P3)
- **action:** remove (duplicate of #registryMatchesSpecTable; apply with B10-P3)
- **why:** registryMatchesSpecTable asserts the exact (key, category) tuples of all six handlers.

## B10-C11

- **test:** backend/src/test/java/com/klabis/notifications/infrastructure/rendering/NotificationMessageFactoryTest.java#dropsApiPrefix (l.39)
- **asserts:** The /api prefix of a relative link is dropped from targetPath.
- **problem:** Dedicated test of an internal helper; this case is already asserted through the rendering entry point.
- **target:** backend/src/test/java/com/klabis/notifications/application/NotificationRenderingTest.java#rendersFeed (l.65)
- **action:** remove (duplicate of #rendersFeed: TestNotificationLinkBuilder '/api/test-targets/{id}' -> '/test-targets/{id}')
- **why:** backend/src/main/java/com/klabis/notifications/infrastructure/rendering/NotificationRenderer.java#context calls NotificationMessageFactory#targetPath for real.

## B10-C12

- **test:** backend/src/test/java/com/klabis/notifications/application/NotificationDeliveryServiceTest.java Email/Push #unknownType (l.323/531), #missingNotification (l.331/539), #failingLookup (l.375/579); backend/src/test/java/com/klabis/notifications/application/CapacityReachedServiceTest.java#notifiesCoordinators, #accommodation (l.41/56); backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationControllerTest.java#requiresAuthentication, #registerRequiresAuthentication, #testNotificationRequiresAuthentication, #removeRequiresAuthentication; backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationControllerTest.java#rejectsTooLongValues, #rejectsMissingFields (loops in one test)
- **asserts:** Same behaviour per channel / limit kind / endpoint / invalid field.
- **problem:** Matrices written as copied methods or for-loops; the 400 cases assert no field key (testing guide: one @ParameterizedTest, assert the field key).
- **target:** same classes
- **action:** rewrite (@EnumSource for channel and kind, @MethodSource for 401 endpoints and 400 payloads with the error field key)
- **why:** backend/src/main/java/com/klabis/notifications/application/NotificationDeliveryService.java#deliver runs the same code for EMAIL and PUSH in these cases.

## B10-C13

- **test:** backend/src/test/java/com/klabis/notifications/application/NotificationTypesTest.java#listsAll (l.23), #typesOfCategory (l.49), #handlerWithoutCategory (l.61)
- **asserts:** NotificationTypes collects handlers, groups them by category and rejects one without category.
- **problem:** Mocks NotificationTypeHandler, a domain service interface of the module under test.
- **target:** same class
- **action:** rewrite (small record/anonymous implementation of the two-method interface)
- **why:** backend/src/main/java/com/klabis/notifications/domain/NotificationTypeHandler.java has only type() and category().
