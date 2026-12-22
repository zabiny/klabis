import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test, type ApiClient} from '../support/fixtures';
import {czkText, findMemberIdByName, memberAccount, setBalance, splitName} from '../support/membersApi';
import {expectActing, personas, type Persona} from '../support/personas';
import type {Linked} from '../support/halApi';
import {select} from '../support/ui';
import {bell, eventually, openFeed} from '../support/notificationsPages';

const {Given, When, Then} = createBdd(test);

const feedItem = (page: Page, title: string) =>
    page.getByRole('listitem').filter({hasText: title}).first();

const openFeedAs = async (actAs: (persona: Persona) => Promise<unknown>, page: Page, persona: Persona) => {
    await actAs(persona);
    await openFeed(page);
};

// Runs the action and waits for the feed request carrying the given query parameter.
const afterFeedResponse = async (page: Page, parameter: string, trigger: () => Promise<unknown>) => {
    const answered = page.waitForResponse((response) =>
        response.request().method() === 'GET' && new RegExp(`/api/notifications/feed(?:\\?|\\?.*&)${parameter}`).test(response.url()));
    await trigger();
    expect((await answered).ok(), `feed request with ${parameter} was not answered successfully`).toBe(true);
};

const expectEveryItemContains = async (page: Page, text: string, count?: number) => {
    const items = page.getByRole('listitem');
    await expect(items.first()).toBeVisible();
    await expect.poll(async () => {
        const texts = await items.allTextContents();
        return (count === undefined ? texts.length > 0 : texts.length === count) && texts.every((item) => item.includes(text));
    }).toBe(true);
};

Given('{persona} has read all notifications', async ({apiAs}, persona: Persona) => {
    const member = apiAs(personas[persona]);
    const feed = await member.follow(await member.root(), 'notificationFeed') as Linked;
    if (feed._templates?.markAllNotificationsRead) {
        await member.post(member.templateTarget(feed, 'markAllNotificationsRead'), {});
    }
});

When('{persona} opens the notification {string}', async ({page, actAs}, persona: Persona, title: string) => {
    await openFeedAs(actAs, page, persona);
    await eventually(page, () => expect(feedItem(page, title).getByText('Nepřečtené')).toBeVisible());
    await feedItem(page, title).getByRole('button').click();
});

Then('{persona} has {int} unread notification', async ({page, actAs}, persona: Persona, count: number) => {
    await actAs(persona);
    await eventually(page, () => expect(bell(page)).toHaveAccessibleName(`Notifikace, nepřečtené: ${count}`));
});

Then('{persona}\'s newest notification is {string} saying {string}', async ({page, actAs}, persona: Persona, title: string, text: string) => {
    await actAs(persona);
    await openFeed(page);
    await eventually(page, async () => {
        const newest = page.getByRole('listitem').first();
        await expect(newest).toContainText(title);
        await expect(newest).toContainText(text);
        await expect(newest.getByText('Nepřečtené')).toBeVisible();
    });
});

const TOMAS_FULL_NAME = 'Tomáš Testovací';

const unreadNotifications = async (member: ApiClient) => {
    const count = await member.follow(await member.root(), 'unreadNotificationCount');
    return (count as {unreadCount: number}).unreadCount;
};

const totalNotifications = async (member: ApiClient) => {
    const feed = await member.follow(await member.root(), 'notificationFeed');
    return ((feed as {page?: {totalElements: number}}).page?.totalElements) ?? 0;
};

// Assumes each charge crossing below zero yields exactly one notification for Tomáš. Each notification is a separate drop below zero:
// the balance goes back to a positive value before every charge. Other scenarios of Tomáš mark everything read and set the balance
// themselves, so none relies on a small feed; the balance is left at 0 CZK anyway.
const createNotificationsForTomas = async (admin: ApiClient, tomas: ApiClient, count: number) => {
    const {firstName, lastName} = splitName(TOMAS_FULL_NAME);
    const memberPath = `/api/members/${await findMemberIdByName(admin, firstName, lastName)}`;
    const before = await totalNotifications(tomas);
    await setBalance(admin, memberPath, 10);
    // The account is resolved only once: resolving it for every charge makes the larger set-ups exceed the test timeout.
    const account = await memberAccount(admin, memberPath);
    for (let created = 0; created < count; created++) {
        await admin.post(admin.templateTarget(account, 'charge'), {amount: czkText(20)});
        await admin.post(admin.templateTarget(account, 'deposit'), {amount: czkText(20)});
    }
    await setBalance(admin, memberPath, 0);
    await expect.poll(() => totalNotifications(tomas), {timeout: 60_000}).toBeGreaterThanOrEqual(before + count);
};

Given('Tomáš has at least {int} unread notifications', async ({apiAs}, count: number) => {
    const tomas = apiAs(personas.Tomáš);
    const existing = await unreadNotifications(tomas);
    if (existing < count) await createNotificationsForTomas(apiAs('admin'), tomas, count - existing);
});

Given('Tomáš receives {int} new notifications', async ({apiAs}, count: number) => {
    await createNotificationsForTomas(apiAs('admin'), apiAs(personas.Tomáš), count);
});

const expectNewestNotifications = async (page: Page, member: ApiClient, shown: number) => {
    const total = await unreadNotifications(member);
    await expect(page.getByText(`Zobrazeno ${shown} z ${total}`)).toBeVisible();
    await expect(page.getByRole('listitem')).toHaveCount(shown);
};

Given('{persona} has the notification feed open showing the {int} newest notifications', async ({page, actAs, apiAs}, persona: Persona, shown: number) => {
    await openFeedAs(actAs, page, persona);
    await expectNewestNotifications(page, apiAs(personas[persona]), shown);
});

Given('{persona} has the notification feed open', async ({actAs, page}, persona: Persona) => {
    await openFeedAs(actAs, page, persona);
});

When('{persona} opens the notification feed', async ({page, actAs}, persona: Persona) => {
    await openFeedAs(actAs, page, persona);
});

When('{persona} shows only notifications of the category {string}', async ({page, currentRole}, persona: Persona, category: string) => {
    expectActing(currentRole, persona);
    await afterFeedResponse(page, 'category=', () => select(page, 'Kategorie', category));
});

Then('{persona} finds the invitation to the free group {name} in the listed notifications', async ({page, currentRole}, persona: Persona, name: string) => {
    expectActing(currentRole, persona);
    await eventually(page, () => expect(feedItem(page, `Pozvánka do skupiny ${name}`)).toBeVisible());
});

Then('{persona} finds no {string} notification in the listed notifications', async ({page, currentRole}, persona: Persona, title: string) => {
    expectActing(currentRole, persona);
    await expect(page.getByRole('listitem').filter({hasText: title})).toHaveCount(0);
});

const unreadOnly = (page: Page) => page.getByLabel('Jen nepřečtené');

When('{persona} shows read notifications too', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await expect(unreadOnly(page)).toBeChecked();
    // The request omits the unread parameter altogether when read notifications are wanted too.
    const answered = page.waitForResponse((response) => {
        const url = new URL(response.url());
        return response.request().method() === 'GET' && url.pathname.endsWith('/api/notifications/feed') && !url.searchParams.has('unread');
    });
    await unreadOnly(page).uncheck();
    expect((await answered).ok(), 'feed request without the unread restriction was not answered successfully').toBe(true);
});

Then('{persona} sees read notifications along with the {int} unread ones', async ({page, currentRole, apiAs}, persona: Persona, unread: number) => {
    expectActing(currentRole, persona);
    await expect(unreadOnly(page)).not.toBeChecked();
    const total = await totalNotifications(apiAs(personas[persona]));
    expect(total, 'there is no read notification to show').toBeGreaterThan(unread);
    const items = page.getByRole('listitem');
    await expect(items).toHaveCount(Math.min(total, 20));
    await expect(items.filter({hasText: 'Nepřečtené'})).toHaveCount(unread);
});

When('{persona} opens a listed notification and returns with the back button', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    const feedPath = new URL(page.url()).pathname;
    await page.getByRole('listitem').first().getByRole('button').click();
    await page.waitForURL((url) => url.pathname !== feedPath);
    await afterFeedResponse(page, 'unread=true', () => page.goBack());
});

Then('{persona} still sees only unread notifications, now {int} of them', async ({page, currentRole}, persona: Persona, count: number) => {
    expectActing(currentRole, persona);
    await expect(unreadOnly(page)).toBeChecked();
    await expectEveryItemContains(page, 'Nepřečtené', count);
});

Then('{persona} sees only the {int} unread notifications', async ({page, currentRole}, persona: Persona, count: number) => {
    expectActing(currentRole, persona);
    await expect(unreadOnly(page)).toBeChecked();
    await expectEveryItemContains(page, 'Nepřečtené', count);
});

When('{persona} loads older notifications', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await afterFeedResponse(page, 'size=\\d+', () => page.getByRole('button', {name: 'Načíst další'}).click());
});

Then('{persona} sees the {int} newest notifications', async ({page, currentRole, apiAs}, persona: Persona, shown: number) => {
    expectActing(currentRole, persona);
    await expectNewestNotifications(page, apiAs(personas[persona]), shown);
});

When('{persona} opens the notification settings from the feed', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await page.getByRole('button', {name: 'Nastavení notifikací'}).click();
});
