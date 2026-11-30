@spec:notifications
Feature: Notification feed
  Members read their notifications on the "Notifikace" page, newest first, one page at a time.
  Tomáš is a club member whose account a finance manager charges below zero.

  # Not automated here (covered by `NotificationFeedPage.test`):
  # - "User changes the page size": "changes the page size and returns to the first page".
  # - "Page is kept after opening a notification and going back": "restores page and size from the URL"
  #   (page and size live in the address, so the browser's back button returns to the same page).
  # - "Few notifications": "lists all notifications and disables both paging controls when everything fits on one page".
  # - "Filter offers every known type" (also types without a notification of the user): `NotificationFeedPage.test`
  #   "offers "Vše" first, then the types in server order" and "requests the types through the notificationTypes link";
  #   `NotificationFeedControllerTest` "GET types lists registered types in display order with labels and a self link,
  #   for any authenticated user" and "GET feed links the notification type catalogue".
  # - "No notification of the chosen type": `NotificationFeedPage.test` "explains an empty filtered feed";
  #   `NotificationRepositoryTest` "filters by type and counts only the filtered set" (other type gives an empty page);
  #   `NotificationFeedControllerTest` "GET feed with an unknown type answers an empty page, not 400".
  # - "Changing the filter returns to the first page": `NotificationFeedPage.test`
  #   "puts the chosen type into the URL and returns to the first page" (the type lives in the address, which also
  #   keeps it on reload and back navigation; "removes the type from the URL when "Vše" is chosen").
  # - "Marking all read ignores the filter": `NotificationFeedControllerTest` "POST read-all marks all notifications of the user read",
  #   `NotificationFeedServiceTest` "markAllRead marks every unread notification of the user with one bulk update" and
  #   `NotificationRepositoryTest` "markAllRead updates only the recipient's unread rows" - the operation takes only the recipient,
  #   no type; `NotificationFeedPage.test` "marks all read through the unchanged template while a type filter is active".

  Rule: The notification feed is paged

    Scenario: User browses to older notifications
      Given Tomáš has at least 11 notifications
      And Tomáš has the notification feed open showing 10 notifications per page
      When Tomáš moves to the next page of notifications
      Then Tomáš sees the notifications from the 11th one onwards

  Rule: The notification feed can be narrowed to one notification type

    Scenario: User shows only one type
      Given Tomáš has at least 2 notifications
      And Tomáš has the notification feed open
      When Tomáš shows only notifications of the type "Záporný zůstatek"
      Then Tomáš sees only notifications of the type "Záporný zůstatek"
      And Tomáš can choose between "Vše" and "Záporný zůstatek"

  Rule: The feed links to the notification settings

    Scenario: User opens settings from the feed
      When Tomáš opens the notification settings from the feed
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected
