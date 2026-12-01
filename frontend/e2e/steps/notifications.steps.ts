import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test, type ApiClient} from '../support/fixtures';
import {chargeTo, findMemberIdByName, setBalance, splitName} from '../support/membersApi';
import {expectActing, personas, type Persona} from '../support/personas';
import type {Linked} from '../support/halApi';
import {select} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const bell = (page: Page) => page.getByRole('link', {name: /^Notifikace/});

const feedItem = (page: Page, title: string) =>
    page.getByRole('listitem').filter({hasText: title}).first();

// Notifications are delivered asynchronously after the commit of the transaction, so the page is reloaded until they arrive.
const eventually = async (page: Page, check: () => Promise<void>) => {
    let attempt = 0;
    await expect(async () => {
        if (attempt++ > 0) await page.reload();
        await check();
    }).toPass({timeout: 20_000, intervals: [500, 1000, 1500]});
};

const openFeed = async (page: Page) => {
    await bell(page).click();
    await expect(page.getByRole('heading', {name: 'Notifikace', exact: true})).toBeVisible();
};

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

Then('{persona}\'s newest notification is {string} saying {string}', async ({page, currentRole}, persona: Persona, title: string, text: string) => {
    expectActing(currentRole, persona);
    await openFeed(page);
    const newest = page.getByRole('listitem').first();
    await expect(newest).toContainText(title);
    await expect(newest).toContainText(text);
    await expect(newest.getByText('Nepřečtené')).toBeVisible();
});

const TOMAS_FULL_NAME = 'Tomáš Testovací';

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
    for (let created = 0; created < count; created++) {
        await setBalance(admin, memberPath, 10);
        await chargeTo(admin, memberPath, 20);
    }
    await setBalance(admin, memberPath, 0);
    await expect.poll(() => totalNotifications(tomas), {timeout: 60_000}).toBeGreaterThanOrEqual(before + count);
};

Given('Tomáš has at least {int} notifications', async ({apiAs}, count: number) => {
    const tomas = apiAs(personas.Tomáš);
    const existing = await totalNotifications(tomas);
    if (existing < count) await createNotificationsForTomas(apiAs('admin'), tomas, count - existing);
});

Given('Tomáš receives {int} new notifications', async ({apiAs}, count: number) => {
    await createNotificationsForTomas(apiAs('admin'), apiAs(personas.Tomáš), count);
});

const expectNewestNotifications = async (page: Page, member: ApiClient, shown: number) => {
    const total = await totalNotifications(member);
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

When('{persona} shows only notifications of the type {string}', async ({page, currentRole}, persona: Persona, type: string) => {
    expectActing(currentRole, persona);
    await afterFeedResponse(page, 'type=', () => select(page, 'Typ notifikace', type));
});

Then('{persona} sees only notifications of the type {string}', async ({page, currentRole}, persona: Persona, type: string) => {
    expectActing(currentRole, persona);
    await expectEveryItemContains(page, type);
});

Then('{persona} can choose between {string} and {string}', async ({page, currentRole}, persona: Persona, first: string, second: string) => {
    expectActing(currentRole, persona);
    await expect(page.getByLabel('Typ notifikace').getByRole('option')).toHaveText([first, second]);
});

const showOnlyUnread = (page: Page) =>
    afterFeedResponse(page, 'unread=true', () => page.getByLabel('Jen nepřečtené').check());

When('{persona} shows only unread notifications', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await showOnlyUnread(page);
});

Given('{persona} has the notification feed open showing only unread notifications', async ({page, actAs}, persona: Persona) => {
    await openFeedAs(actAs, page, persona);
    await showOnlyUnread(page);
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
    await expect(page.getByLabel('Jen nepřečtené')).toBeChecked();
    await expectEveryItemContains(page, 'Nepřečtené', count);
});

Then('{persona} sees only the {int} unread notifications', async ({page, currentRole}, persona: Persona, count: number) => {
    expectActing(currentRole, persona);
    await expectEveryItemContains(page, 'Nepřečtené', count);
});

When('{persona} loads older notifications', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await afterFeedResponse(page, 'page=0&size=40', () => page.getByRole('button', {name: 'Načíst další'}).click());
});

Then('{persona} sees the {int} newest notifications', async ({page, currentRole, apiAs}, persona: Persona, shown: number) => {
    expectActing(currentRole, persona);
    await expectNewestNotifications(page, apiAs(personas[persona]), shown);
});

When('{persona} opens the notification settings from the feed', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await page.getByRole('button', {name: 'Nastavení notifikací'}).click();
});
