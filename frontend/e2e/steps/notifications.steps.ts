import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {expectActing, personas, type Persona} from '../support/personas';
import type {Linked} from '../support/halApi';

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

Given('{persona} has read all notifications', async ({apiAs}, persona: Persona) => {
    const member = apiAs(personas[persona]);
    const feed = await member.follow(await member.root(), 'notificationFeed') as Linked;
    if (feed._templates?.markAllNotificationsRead) {
        await member.post(member.templateTarget(feed, 'markAllNotificationsRead'), {});
    }
});

When('{persona} opens the notification {string}', async ({page, actAs}, persona: Persona, title: string) => {
    await actAs(persona);
    await openFeed(page);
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
