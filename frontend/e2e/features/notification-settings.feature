@spec:notifications
Feature: Notification settings
  Members choose per notification type whether it reaches them by push and by e-mail.
  Tomáš is a club member who changes his own settings.

  # Not automated: "Settings are shown even without push devices" and the effect of a setting
  # on the next delivered notification (covered by backend tests).
  # The scenario below is skipped until the first real notification type is registered
  # (negative-balance "Záporný zůstatek", task 5.2 of introduce-notification-feed): without a type the table has no rows.

  Rule: The user switches each channel on or off for each notification type independently

    @skip
    Scenario: User switches off e-mail for a type
      Given e-mail is switched on for the notification type "Záporný zůstatek" of Tomáš
      When Tomáš switches off e-mail for the notification type "Záporný zůstatek" and saves
      Then e-mail is shown switched off for the notification type "Záporný zůstatek" after Tomáš reloads the page

    @skip
    Scenario: Setting persists
      Given push is switched off for the notification type "Záporný zůstatek" of Tomáš
      When Tomáš opens the notification settings
      Then push is shown switched off for the notification type "Záporný zůstatek"
