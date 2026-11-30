@spec:notifications
Feature: Notification feed
  Members read their notifications on the "Notifikace" page, newest first, one page at a time.
  Tomáš is a club member whose account a finance manager charges below zero.

  # Not automated here (covered by `NotificationFeedPage.test`):
  # - "User changes the page size": "changes the page size and returns to the first page".
  # - "Page is kept after opening a notification and going back": "restores page and size from the URL"
  #   (page and size live in the address, so the browser's back button returns to the same page).
  # - "Few notifications": "lists all notifications and disables both paging controls when everything fits on one page".

  Rule: The notification feed is paged

    Scenario: User browses to older notifications
      Given Tomáš has at least 11 notifications
      And Tomáš has the notification feed open showing 10 notifications per page
      When Tomáš moves to the next page of notifications
      Then Tomáš sees the notifications from the 11th one onwards

  Rule: The feed links to the notification settings

    Scenario: User opens settings from the feed
      When Tomáš opens the notification settings from the feed
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected
