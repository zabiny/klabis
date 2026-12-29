# notifications Specification

## Purpose

Keeps every user informed about things in the club that concern them: an in-app feed of their notifications, a choice of which notification types also reach them by push or e-mail, and routing of notifications about a minor to the minor and their legal guardians.

## Requirements

### Requirement: Notification Bell Shows Unread Notifications

The top bar SHALL show a bell to every logged-in user. The bell SHALL show the number of the user's unread notifications, or no number when there are none. Clicking the bell SHALL open the "Notifikace" page.

#### Scenario: User has unread notifications

- **GIVEN** the user has three unread notifications
- **WHEN** the user looks at the top bar
- **THEN** the bell shows the number 3

#### Scenario: User has no unread notifications

- **GIVEN** all of the user's notifications are read
- **WHEN** the user looks at the top bar
- **THEN** the bell shows no number

#### Scenario: User opens the feed from the bell

- **WHEN** the user clicks the bell
- **THEN** the "Notifikace" page opens

#### Scenario: Many unread notifications

- **GIVEN** the user has 120 unread notifications
- **WHEN** the user looks at the top bar
- **THEN** the bell shows "99+"

### Requirement: Notification Feed Lists The User's Notifications

The "Notifikace" page SHALL list the notifications addressed to the current user that match the filters (by default only the unread ones), newest first. Each notification SHALL show its title, its text and when it was created. Unread notifications SHALL be visually distinguished from read ones. A user SHALL see only notifications addressed to them.

#### Scenario: User sees their notifications

- **GIVEN** the user received a notification yesterday and another one today and has opened neither
- **WHEN** the user opens the "Notifikace" page
- **THEN** both notifications are listed with title, text and creation time
- **AND** today's notification is listed first

#### Scenario: Unread notification is highlighted

- **GIVEN** the user has one read and one unread notification
- **WHEN** the user opens the "Notifikace" page and switches "Jen nepřečtené" off
- **THEN** both notifications are listed
- **AND** the unread notification is visually distinguished from the read one

#### Scenario: Notifications of other users are not visible

- **GIVEN** a notification was sent to another member
- **WHEN** the user opens the "Notifikace" page
- **THEN** that notification is not listed

#### Scenario: Empty feed

- **GIVEN** the user has no notifications
- **WHEN** the user opens the "Notifikace" page and switches "Jen nepřečtené" off
- **THEN** the page states that there are no notifications
- **AND** with "Jen nepřečtené" on, it states that there are no unread notifications

#### Scenario: Empty state names the active filters

- **GIVEN** the user has only read notifications and none of the category "Finance"
- **WHEN** the user chooses "Finance" in the "Kategorie" filter with "Jen nepřečtené" on
- **THEN** the page states that there are no unread notifications of this category

### Requirement: Opening A Notification Marks It Read

Clicking a notification in the feed SHALL mark it read and open the page the notification refers to. A notification without a specific page SHALL only be marked read.

#### Scenario: User opens an unread notification

- **GIVEN** the user has an unread notification that refers to a page in the application
- **WHEN** the user clicks the notification on the "Notifikace" page
- **THEN** the page the notification refers to opens
- **AND** when the user returns to the feed the notification is no longer among the listed unread ones (with "Jen nepřečtené" off it is shown as read)
- **AND** the number on the bell decreases by one

### Requirement: Marking All Notifications Read

The "Notifikace" page SHALL offer "Označit vše jako přečtené" while the user has unread notifications. It SHALL mark all of the user's notifications read.

#### Scenario: User marks all notifications read

- **GIVEN** the user has five unread notifications
- **WHEN** the user clicks "Označit vše jako přečtené"
- **THEN** the feed lists no unread notification (with "Jen nepřečtené" off, all notifications are shown as read)
- **AND** the bell shows no number

#### Scenario: Nothing to mark

- **GIVEN** all of the user's notifications are read
- **WHEN** the user opens the "Notifikace" page
- **THEN** "Označit vše jako přečtené" is not offered

### Requirement: Notifications Expire After 90 Days

Notifications SHALL disappear from the feed 90 days after they were created, whether they were read or not. The user SHALL NOT be able to delete individual notifications.

#### Scenario: Old notification disappears

- **GIVEN** the user received a notification 91 days ago
- **WHEN** the user opens the "Notifikace" page
- **THEN** that notification is not listed

#### Scenario: Notification cannot be deleted

- **WHEN** the user views a notification on the "Notifikace" page
- **THEN** no action to delete the notification is offered

### Requirement: Feed Links To Notification Settings

The "Notifikace" page SHALL offer a button "Nastavení notifikací" next to "Označit vše jako přečtené", styled like the action buttons on the other list pages, that opens the "Nastavení notifikací" tab.

#### Scenario: User opens settings from the feed

- **WHEN** the user clicks the "Nastavení notifikací" button on the "Notifikace" page
- **THEN** the "Nastavení notifikací" tab of the "Nastavení" page opens

### Requirement: Feed Receives Every Notification

Every notification addressed to a user SHALL appear in the user's feed, regardless of the user's notification settings. The settings SHALL govern only delivery by push and e-mail.

#### Scenario: Notification with push and e-mail switched off

- **GIVEN** the user has switched off both push and e-mail for a notification category
- **WHEN** a notification of that category is created for the user
- **THEN** the user receives no push notification and no e-mail
- **AND** the notification appears in the user's feed

### Requirement: Default Notification Settings

Until a user changes a setting, each notification category SHALL use the defaults given for it in the list of notification categories, the same for adults and minors. A newly introduced category SHALL start with its defaults for every user, including users who changed other settings before.

#### Scenario: Member who never changed the settings

- **GIVEN** an adult member who never changed their notification settings
- **WHEN** the member opens the "Nastavení notifikací" tab
- **THEN** every notification category shows push and e-mail as given by its defaults

#### Scenario: Minor who never changed the settings

- **GIVEN** a minor member whose settings were never changed
- **WHEN** a legal guardian views the minor's notification settings
- **THEN** every notification category shows push and e-mail as given by its defaults

#### Scenario: New notification type added later

- **GIVEN** a member who switched off e-mail for an existing notification category
- **WHEN** a new category is introduced for a part of the application without notifications so far
- **THEN** the new category is shown with its defaults
- **AND** the existing category keeps e-mail switched off

### Requirement: Push Delivery Follows The Settings

When a notification is created for a user and the user has push switched on for its category, the system SHALL send it as a push notification to all of the user's notification devices. A push notification SHALL never contain sensitive personal data such as an account balance.

#### Scenario: Push is on

- **GIVEN** the user has push switched on for a notification category and has a phone with notifications enabled
- **WHEN** a notification of that category is created for the user
- **THEN** the phone shows the notification

#### Scenario: Push is off

- **GIVEN** the user has push switched off for a notification category
- **WHEN** a notification of that category is created for the user
- **THEN** none of the user's devices shows a notification

### Requirement: E-mail Delivery Follows The Settings

When a notification is created and e-mail is switched on for its category, the system SHALL send it by e-mail immediately after the change that caused it is saved. An e-mail SHALL carry the notification's title and text and a link to the page it refers to. A recipient without an e-mail address SHALL be skipped. A failed e-mail SHALL NOT undo the change that caused it.

#### Scenario: E-mail is on

- **GIVEN** the member has e-mail switched on for a notification category
- **WHEN** a notification of that category is created for the member
- **THEN** the member receives an e-mail with the notification's title, text and a link to the page it refers to

#### Scenario: E-mail is off

- **GIVEN** the member has e-mail switched off for a notification category
- **WHEN** a notification of that category is created for the member
- **THEN** no e-mail is sent

#### Scenario: Member without an e-mail address

- **GIVEN** a member without an e-mail address and with e-mail switched on
- **WHEN** a notification is created for the member
- **THEN** no e-mail is sent
- **AND** the notification still appears in the member's feed

#### Scenario: Mail server is unavailable

- **GIVEN** the mail server is unavailable
- **WHEN** a change is saved that creates a notification with e-mail switched on
- **THEN** the change is saved
- **AND** the notification appears in the recipient's feed

### Requirement: Notifications About A Minor Are Routed To Their Guardians

A notification about a minor SHALL appear in the feed of the minor and of every legal guardian of the minor, including guardians who are not members. E-mail, when switched on in the minor's settings, SHALL go to every legal guardian and to the minor's own e-mail if the minor has one. Push, when switched on in the minor's settings, SHALL go to the devices of every legal guardian and never to the minor's devices.

#### Scenario: Minor with two guardians and push off

- **GIVEN** a minor with an own e-mail, two legal guardians, e-mail on and push off in the minor's settings
- **WHEN** a notification about the minor is created
- **THEN** the notification appears in the feed of the minor and of both guardians
- **AND** an e-mail is sent to both guardians and to the minor
- **AND** no push notification is sent

#### Scenario: Minor with push on

- **GIVEN** a minor whose settings have push switched on, two legal guardians with notifications enabled on their phones, and a minor with notifications enabled on their own phone
- **WHEN** a notification about the minor is created
- **THEN** both guardians' phones show the notification
- **AND** the minor's phone shows no push notification for it

#### Scenario: Guardian's own settings do not apply to their child's notifications

- **GIVEN** a guardian who switched off e-mail for a notification category in their own settings
- **AND** their minor child has e-mail switched on for that category
- **WHEN** a notification of that category is created about the child
- **THEN** the guardian receives the e-mail about the child

#### Scenario: Guardian sees which child the notification is about

- **WHEN** a guardian opens a notification about their minor child in the feed
- **THEN** the notification names the child
- **AND** clicking it opens the page the notification refers to for the child

### Requirement: Guardians Manage A Minor's Notification Settings

Each legal guardian SHALL see, on their own "Nastavení notifikací" tab, a separate section for each of their minor children with the child's notification settings, and SHALL be able to change them. A minor SHALL see their own notification settings read-only, with a note that their legal guardians manage them. Once the member turns 18, the member SHALL manage their settings and the former guardians' section for them SHALL disappear.

#### Scenario: Guardian changes a child's settings

- **GIVEN** a guardian of two minor children
- **WHEN** the guardian opens the "Nastavení notifikací" tab
- **THEN** a section for each child is shown with the child's notification settings
- **AND** the guardian can switch e-mail off for one child without affecting the other

#### Scenario: Minor views their settings

- **WHEN** a minor opens the "Nastavení notifikací" tab
- **THEN** their notification settings are shown read-only
- **AND** a note says that their legal guardians manage them

#### Scenario: Member turns 18

- **GIVEN** a minor whose guardians switched e-mail off in their settings
- **WHEN** the member turns 18 and is no longer a minor
- **THEN** the member can change their notification settings, starting from the values the guardians set
- **AND** push notifications now reach the member's own devices instead of the former guardians'
- **AND** the former guardians no longer see a section for the member

#### Scenario: Unrelated user cannot change a member's settings

- **WHEN** a member who is neither the minor nor one of their legal guardians tries to change the minor's notification settings
- **THEN** the change is refused

### Requirement: Suspended Members Keep Receiving Notifications

A member whose membership is suspended SHALL keep receiving notifications in the feed and over the channels switched on in their settings.

#### Scenario: Suspended member receives a notification

- **GIVEN** a member whose membership is suspended
- **WHEN** a notification is created for the member
- **THEN** the member receives it in the feed and by the channels switched on in their settings, as any other member would

### Requirement: Notification Feed Loads More Notifications

The "Notifikace" page SHALL first show the 20 newest notifications and offer "Načíst další" to append the next 20 older ones until all are shown. It SHALL state how many are shown out of how many match the filters. The number shown SHALL be kept on reload and on return with the browser's back button, listing the newest matching notifications at that moment.

#### Scenario: User loads older notifications

- **GIVEN** the user has 45 unread notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** the 20 newest notifications are listed and the page states "Zobrazeno 20 z 45"
- **WHEN** the user clicks "Načíst další"
- **THEN** the 40 newest notifications are listed, newest first, and the page states "Zobrazeno 40 z 45"

#### Scenario: User loads the last notifications

- **GIVEN** the user has 45 unread notifications and 40 of them are shown
- **WHEN** the user clicks "Načíst další"
- **THEN** all 45 notifications are listed and "Načíst další" is no longer offered

#### Scenario: Loaded notifications are kept after opening a notification and going back

- **GIVEN** the user has switched "Jen nepřečtené" off and loaded 40 notifications
- **WHEN** the user opens a notification and returns with the browser's back button
- **THEN** the same 40 notifications are listed again

#### Scenario: Loaded notifications are kept after reloading the page

- **GIVEN** the user has loaded 40 notifications
- **WHEN** the user reloads the page
- **THEN** the same 40 notifications are listed again

#### Scenario: Few notifications

- **GIVEN** the user has 5 unread notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** all 5 notifications are listed and "Načíst další" is not offered

### Requirement: Notification Feed Filters Unread Notifications

The "Notifikace" page SHALL offer a filter "Jen nepřečtené" that, when switched on, lists only the user's unread notifications. It SHALL combine with the "Kategorie" filter, SHALL start again with the 20 newest matching notifications when changed, and SHALL be kept when the user reloads the page or returns to it with the browser's back button. It is on by default; switching it off lists read notifications too.

#### Scenario: User shows only unread notifications

- **GIVEN** the user has two unread and three read notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** "Jen nepřečtené" is switched on and only the two unread notifications are listed
- **AND** after the user switches "Jen nepřečtené" off, all five notifications are listed

#### Scenario: Unread filter combined with the type filter

- **GIVEN** the user has unread notifications of the category "Finance" and of another category
- **WHEN** the user keeps "Jen nepřečtené" on and chooses "Finance" in the "Kategorie" filter
- **THEN** only the unread "Finance" notifications are listed

#### Scenario: No unread notifications

- **GIVEN** the user has read all their notifications
- **WHEN** the user opens the "Notifikace" page
- **THEN** the page states that there are no unread notifications
- **AND** the user can switch "Jen nepřečtené" off to see the read ones

#### Scenario: Opened notification leaves the unread list

- **GIVEN** "Jen nepřečtené" is switched on and an unread notification is listed
- **WHEN** the user opens that notification and returns with the browser's back button
- **THEN** "Jen nepřečtené" is still switched on and the opened notification is no longer listed

#### Scenario: Switching the filter returns to the first page

- **GIVEN** the user has switched "Jen nepřečtené" off and loaded 40 notifications
- **WHEN** the user switches "Jen nepřečtené" on again
- **THEN** only the 20 newest unread notifications are listed

### Requirement: Notification Categories In The Settings

The "Nastavení notifikací" tab SHALL offer one row per notification category with the defaults below. Every notification type belongs to exactly one category.

| Category | Types | Push | E-mail |
|---|---|---|---|
| Finance | Záporný zůstatek | on | on |
| Tréninkové skupiny | Zařazení do tréninkové skupiny | on | off |
| Skupiny | Pozvánky do skupin, Změny ve skupinách | on | on |
| Přihlášky | Přihlášky někým jiným | on | on |
| Vedoucí akce | Naplněná kapacita akce | on | on |

#### Scenario: Settings list every category

- **WHEN** the user opens the "Nastavení notifikací" tab
- **THEN** each category from the list above is shown as its own row with its name
- **AND** no row is shown for an individual notification type

### Requirement: A Notification Type Follows Its Category's Settings

The push and e-mail setting of a notification type SHALL be the setting of its category. Wherever delivery depends on a notification setting, the setting of the notification's category applies.

#### Scenario: One switch covers both group notifications

- **GIVEN** the user switched off e-mail for the category "Skupiny"
- **WHEN** the user is invited to a free group and later a membership change in a free group concerns them
- **THEN** both notifications appear in the feed
- **AND** neither of them is sent by e-mail

#### Scenario: Other categories are not affected

- **GIVEN** the user switched off push for the category "Skupiny"
- **WHEN** someone else registers the user for an event
- **THEN** the user receives the "Přihlášky někým jiným" notification by push

### Requirement: New Notification Types Join A Category

A new notification type SHALL join the existing category that fits the topic of the notification and the role of its recipient (for example money → "Finance", membership in a free group → "Skupiny") and follow that category's setting from the start. A new category SHALL be introduced only when no existing category fits.

#### Scenario: New type fits an existing category

- **GIVEN** a member who switched off e-mail for the category "Přihlášky"
- **WHEN** a new notification type about registrations of the member is introduced
- **THEN** the settings tab shows no new row
- **AND** the member receives the new notifications without e-mail

#### Scenario: No existing category fits

- **WHEN** notifications are introduced whose topic and recipient fit no existing category
- **THEN** the settings tab shows a new category row with its defaults

### Requirement: Notification Settings Per Category And Channel

The "Nastavení notifikací" tab SHALL show a table with one row per notification category and one column per delivery channel, push and e-mail. The user SHALL be able to switch each channel on or off for each category independently. The settings SHALL apply to all of the user's devices and SHALL take effect for the next notification.

#### Scenario: User switches off e-mail for a category

- **GIVEN** e-mail is on for the category "Finance"
- **WHEN** the user switches off e-mail in the "Finance" row and saves
- **THEN** the next "Záporný zůstatek" notification reaches the user in the feed and by push, but not by e-mail
- **AND** notifications of the other categories are still delivered by e-mail according to their own rows

#### Scenario: Setting persists

- **GIVEN** the user switched off push for the category "Skupiny" and saved
- **WHEN** the user opens the "Nastavení notifikací" tab again later
- **THEN** push is shown switched off for "Skupiny"

#### Scenario: Settings are shown even without push devices

- **GIVEN** the user has no notification device
- **WHEN** the user opens the "Nastavení notifikací" tab
- **THEN** the table of notification categories and channels is shown

### Requirement: Notification Feed Filters By Category

The "Notifikace" page SHALL offer a filter "Kategorie" with the option "Vše", which is the default, and one option per notification category. Choosing a category SHALL list only notifications of the types in that category, starting again with the 20 newest of them. The chosen category SHALL be kept when the user reloads the page or returns to it with the browser's back button.

#### Scenario: User shows only one category

- **GIVEN** the user has notifications "Pozvánky do skupin", "Změny ve skupinách" and "Záporný zůstatek"
- **WHEN** the user chooses "Skupiny" in the "Kategorie" filter
- **THEN** the invitation and the group change notifications are listed
- **AND** the "Záporný zůstatek" notification is not listed

#### Scenario: Filter offers every category

- **WHEN** the user opens the "Kategorie" filter
- **THEN** it offers "Vše" and every notification category, also categories of which the user has no notification

#### Scenario: No notification of the chosen category

- **GIVEN** the user has no notification of the category "Finance"
- **WHEN** the user chooses "Finance" in the "Kategorie" filter
- **THEN** the page states that there are no notifications of this category

#### Scenario: Changing the filter returns to the first page

- **GIVEN** the user has loaded 60 notifications
- **WHEN** the user chooses a category in the "Kategorie" filter
- **THEN** only the 20 newest notifications of that category are listed

#### Scenario: Marking all read ignores the filter

- **GIVEN** the user has unread notifications of two categories and the filter shows only one of them
- **WHEN** the user chooses "Označit vše jako přečtené"
- **THEN** the unread notifications of both categories are marked read

### Requirement: Notification E-mail Links To The Settings

Every notification e-mail SHALL offer a link "Nastavení notifikací" in its footer, in both the HTML and the plain-text version, so that the recipient can easily switch such e-mails off.

#### Scenario: Member switches off an e-mail they do not want

- **GIVEN** a member who is signed in to Klabis
- **WHEN** they follow the link "Nastavení notifikací" in a notification e-mail
- **THEN** the "Nastavení notifikací" tab opens, where they can switch off e-mail for the notification category

#### Scenario: Recipient is not signed in

- **WHEN** a recipient who is not signed in follows the link "Nastavení notifikací"
- **THEN** they sign in first and then see the notification settings

#### Scenario: Legal guardian receives an e-mail about a child

- **WHEN** a legal guardian follows the link in an e-mail about their minor child
- **THEN** the notification settings open, where they can also change the settings of the child

#### Scenario: Activation e-mail

- **WHEN** a person receives an activation e-mail
- **THEN** its footer does not offer the link, because activation e-mails do not depend on the notification settings
