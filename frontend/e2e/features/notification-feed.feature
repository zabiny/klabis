@spec:notifications
Feature: Notification feed
  Members read their notifications on the "Notifikace" page, newest first, loading older ones on request.
  Tomáš is a club member whose account a finance manager charges below zero.

  # Not automated here (covered by `NotificationFeedPage.test`):
  # - "User loads the last notifications": "hides the button when everything is shown".
  # - "Loaded notifications are kept after opening a notification and going back" and "... after reloading the page":
  #   "requests size from the count in the URL, keeping type" and "raises count from the URL value, not from the number
  #   of shown items" (the shown count lives in the address, so reload and the browser's back button restore it).
  # - "Few notifications": "hides the button for few notifications".
  # - "Filter offers every known type" (also types without a notification of the user): `NotificationFeedPage.test`
  #   "offers "Vše" first, then the types in server order" and "requests the types through the notificationTypes link";
  #   `NotificationFeedControllerTest` "GET types lists registered types in display order with labels and a self link,
  #   for any authenticated user" and "GET feed links the notification type catalogue".
  # - "No notification of the chosen type": `NotificationFeedPage.test` "explains an empty filtered feed";
  #   `NotificationRepositoryTest` "filters by type and counts only the filtered set" (other type gives an empty page);
  #   `NotificationFeedControllerTest` "GET feed with an unknown type answers an empty page, not 400".
  # - "Changing the filter returns to the first page": `NotificationFeedPage.test`
  #   "puts the chosen type into the URL and resets count" (the type lives in the address, which also
  #   keeps it on reload and back navigation; "removes the type from the URL when "Vše" is chosen").
  # - "Marking all read ignores the filter": `NotificationFeedControllerTest` "POST read-all marks all notifications of the user read",
  #   `NotificationFeedServiceTest` "markAllRead marks every unread notification of the user with one bulk update" and
  #   `NotificationRepositoryTest` "markAllRead updates only the recipient's unread rows" - the operation takes only the recipient,
  #   no type; `NotificationFeedPage.test` "marks all read through the unchanged template while a type filter is active".
  # - "Unread filter combined with the type filter": `NotificationFeedPage.test` "combines with the type" and
  #   "keeps the selected type when toggled"; `NotificationFeedControllerTest` "GET feed with unread=true lists only unread,
  #   combines with type and its paging links keep both"; `NotificationFeedServiceTest` "listFeed with unreadOnly restricts to
  #   unread notifications, combined with the type"; `NotificationRepositoryTest` "filters unread combined with type and counts
  #   only the filtered set".
  # - "No unread notifications": `NotificationFeedPage.test` "explains an empty unread feed".
  # - "Switching the filter returns to the first page": `NotificationFeedPage.test` "puts unread into the URL and resets count"
  #   (the filter lives in the address, which also keeps it on reload and back navigation; "removes unread from the URL
  #   when switched off").

  Rule: Older notifications are loaded on request, 20 at a time

    Scenario: User loads older notifications
      Given Tomáš has at least 41 notifications
      And Tomáš has the notification feed open showing the 20 newest notifications
      When Tomáš loads older notifications
      Then Tomáš sees the 40 newest notifications

  Rule: The notification feed can be narrowed to one notification type

    Scenario: User shows only one type
      Given Tomáš has at least 2 notifications
      And Tomáš has the notification feed open
      When Tomáš shows only notifications of the type "Záporný zůstatek"
      Then Tomáš sees only notifications of the type "Záporný zůstatek"
      And Tomáš can choose between "Vše" and these notification types:
        | Záporný zůstatek               |
        | Zařazení do tréninkové skupiny  |

  Rule: The notification feed can be narrowed to unread notifications

    Scenario: User shows only unread notifications
      Given Tomáš has at least 3 notifications
      And Tomáš has read all notifications
      And Tomáš receives 2 new notifications
      And Tomáš has the notification feed open
      When Tomáš shows only unread notifications
      Then Tomáš sees only the 2 unread notifications

    Scenario: Opened notification leaves the unread list
      Given Tomáš has read all notifications
      And Tomáš receives 2 new notifications
      And Tomáš has the notification feed open showing only unread notifications
      When Tomáš opens a listed notification and returns with the back button
      Then Tomáš still sees only unread notifications, now 1 of them

  Rule: The feed links to the notification settings

    Scenario: User opens settings from the feed
      Given Tomáš has the notification feed open
      When Tomáš opens the notification settings from the feed
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected
