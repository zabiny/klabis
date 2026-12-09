@spec:notifications
Feature: Notification settings
  Members choose per notification type whether it reaches them by push and by e-mail.
  Tomáš is a club member who changes his own settings.

  # Not automated: "Settings are shown even without push devices" and the effect of a setting
  # on the next delivered notification (covered by backend tests).

  Rule: The user switches each channel on or off for each notification type independently

    Scenario: User switches off e-mail for a type
      Given e-mail is switched on for the notification type "Záporný zůstatek" of Tomáš
      When Tomáš switches off e-mail for the notification type "Záporný zůstatek" and saves
      Then e-mail is shown switched off for the notification type "Záporný zůstatek" after Tomáš reloads the page

    Scenario: Setting persists
      Given push is switched off for the notification type "Záporný zůstatek" of Tomáš
      When Tomáš opens the notification settings
      Then push is shown switched off for the notification type "Záporný zůstatek"

  Rule: The settings list every notification type the system sends

    Scenario: Settings list every notification type
      When Tomáš opens the notification settings
      Then the notification settings list these types:
        | Záporný zůstatek               |
        | Zařazení do tréninkové skupiny  |
