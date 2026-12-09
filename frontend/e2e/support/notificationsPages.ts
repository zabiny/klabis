import {expect, type Page} from '@playwright/test';

export const bell = (page: Page) => page.getByRole('link', {name: /^Notifikace/});

// Notifications are delivered asynchronously after the commit of the transaction, so the page is reloaded until they arrive.
export const eventually = async (page: Page, check: () => Promise<void>) => {
    let attempt = 0;
    await expect(async () => {
        if (attempt++ > 0) await page.reload();
        await check();
    }).toPass({timeout: 20_000, intervals: [500, 1000, 1500]});
};

export const openFeed = async (page: Page) => {
    await bell(page).click();
    await expect(page.getByRole('heading', {name: 'Notifikace', exact: true})).toBeVisible();
};
