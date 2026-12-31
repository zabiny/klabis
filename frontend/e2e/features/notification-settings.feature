@spec:notifications
Feature: Notification settings
  Members choose per notification category whether it reaches them by push and by e-mail.
  Tomáš is a club member who changes his own settings.

  # Not automated: "Settings are shown even without push devices" and the effect of a setting
  # on the next delivered notification (covered by backend tests).
  # - "Settings list every category": backend `NotificationSettingsServiceTest` (rows per category with defaults) and
  #   frontend `NotificationPreferencesTable.test` "shows a row per category with push and e-mail switches reflecting the
  #   preferences".
  # - "Setting persists": both channels are saved by one update of one table, so "User switches off e-mail for a category"
  #   covers the journey; push switched off is shown by `NotificationPreferencesTable.test` "shows a row per category with
  #   push and e-mail switches reflecting the preferences" and stored by `NotificationPreferencesRepositoryTest.update`.

  Rule: The user switches each channel on or off for each notification category independently

    Scenario: User switches off e-mail for a category
      Given e-mail is switched on for the notification category "Finance" of Tomáš
      When Tomáš switches off e-mail for the notification category "Finance" and saves
      Then e-mail is shown switched off for the notification category "Finance" after Tomáš reloads the page
