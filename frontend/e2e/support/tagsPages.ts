import {expect, type Page} from '@playwright/test';

export const tagsRow = (page: Page) => page.locator('dt', {hasText: /^Štítky$/}).locator('xpath=following-sibling::dd[1]');

export const tagDialog = (page: Page) => page.getByRole('dialog');

export const expectTags = async (page: Page, names: string[]) => {
    await expect(tagsRow(page)).toBeVisible();
    await expect(tagsRow(page).locator('span')).toHaveText(names);
};
