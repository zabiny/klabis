@spec:notifications
Feature: Notification feed
  Members read their notifications on the "Notifikace" page, newest first, loading older ones on request.
  Tomáš is a club member whose account a finance manager charges below zero.

  # Not automated here (covered by `NotificationFeedPage.test`):
  # - "User loads the last notifications": "hides the button when everything is shown".
  # - "Loaded notifications are kept after opening a notification and going back" and "... after reloading the page":
  #   "requests size from the count in the URL, keeping category" and "raises count from the URL value, not from the number
  #   of shown items" (the shown count lives in the address, so reload and the browser's back button restore it).
  # - "Few notifications": "hides the button for few notifications".
  # - "Filter offers every category" (also categories without a notification of the user): `NotificationFeedPage.test`
  #   "is labelled "Kategorie" and offers "Vše" and then every category in server order" and "requests the categories
  #   through the notificationCategories link"; `NotificationFeedControllerTest` "GET categories lists every category in
  #   display order with labels and a self link, for any authenticated user" and "GET feed links the notification
  #   category catalogue".
  # - "No notification of the chosen category": `NotificationFeedPage.test` "states which filters emptied the
  #   feed for /notifications?unread=false&category=GROUPS"; `NotificationFeedControllerTest` "GET feed with an unknown category answers an empty page, not 400".
  # - "Changing the filter returns to the first page": `NotificationFeedPage.test`
  #   "puts the chosen category into the URL and resets count" (the category lives in the address, which also
  #   keeps it on reload and back navigation; "removes the category from the URL when "Vše" is chosen").
  # - "Marking all read ignores the filter": `NotificationFeedControllerTest` "POST read-all marks all notifications of the user read",
  #   `NotificationFeedServiceTest` "markAllRead marks every unread notification of the user with one bulk update" and
  #   `NotificationRepositoryTest` "markAllRead updates only the recipient's unread rows" - the operation takes only the recipient,
  #   no category; `NotificationFeedPage.test` "marks all read through the unchanged template while a category filter is active".
  # - "Unread filter combined with the type filter": `NotificationFeedPage.test` "combines with the category" and
  #   "keeps the selected category when toggled"; `NotificationFeedControllerTest` "GET feed with unread=true lists only unread,
  #   combines with category and its paging links keep both"; `NotificationFeedServiceTest` "listFeed with unread restricts to
  #   unread notifications, combined with the category".
  # - "No unread notifications" and "Empty state names the active filters": the empty state cases of `NotificationFeedPage.test`.
  # - "Switching the filter returns to the first page": `NotificationFeedPage.test` "puts unread=false into the URL when
  #   switched off and resets count" and "removes unread from the URL when switched back on".

  Rule: Older notifications are loaded on request, 20 at a time

    Scenario: User loads older notifications
      Given Tomáš has at least 41 unread notifications
      And Tomáš has the notification feed open showing the 20 newest notifications
      When Tomáš loads older notifications
      Then Tomáš sees the 40 newest notifications

  Rule: The notification feed can be narrowed to one notification category

    Scenario: User shows only one category
      Given Tomáš receives 2 new notifications
      And Jan owns the free group "Dálkový pochod"
      And Jan has invited Tomáš to the free group "Dálkový pochod"
      And Tomáš has the notification feed open
      When Tomáš shows only notifications of the category "Skupiny"
      Then Tomáš finds the invitation to the free group "Dálkový pochod" in the listed notifications
      And Tomáš finds no "Záporný zůstatek" notification in the listed notifications

  Rule: The notification feed lists only unread notifications until the user asks for the read ones too

    Scenario: Feed opens with unread notifications only
      Given Tomáš has at least 3 unread notifications
      And Tomáš has read all notifications
      And Tomáš receives 2 new notifications
      When Tomáš opens the notification feed
      Then Tomáš sees only the 2 unread notifications

    Scenario: User shows read notifications too
      Given Tomáš has at least 3 unread notifications
      And Tomáš has read all notifications
      And Tomáš receives 2 new notifications
      And Tomáš has the notification feed open
      When Tomáš shows read notifications too
      Then Tomáš sees read notifications along with the 2 unread ones

    Scenario: Opened notification leaves the unread list
      Given Tomáš has read all notifications
      And Tomáš receives 2 new notifications
      And Tomáš has the notification feed open
      When Tomáš opens a listed notification and returns with the back button
      Then Tomáš still sees only unread notifications, now 1 of them

  Rule: The feed links to the notification settings

    Scenario: User opens settings from the feed
      Given Tomáš has the notification feed open
      When Tomáš opens the notification settings from the feed
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected
