import {expect} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import type {Persona} from '../support/personas';
import {heading, openFromMenu, select} from '../support/ui';

const {When, Then} = createBdd(test);

When('{persona} filters the attendance overview by training group {name}', async ({page, actAs}, persona: Persona, groupName: string) => {
    await actAs(persona);
    await openFromMenu(page, 'Přehled účasti');
    await expect(heading(page, 'Přehled účasti')).toBeVisible();
    const filtered = page.waitForResponse((response) => response.url().includes('trainingGroupId=') && response.ok());
    await select(page, 'Tréninková skupina', groupName);
    await filtered;
});

Then('the attendance overview lists member {name}', async ({page}, lastName: string) => {
    await expect(page.getByRole('row').filter({hasText: lastName})).toBeVisible();
});

Then('the attendance overview does not list member {name}', async ({page}, lastName: string) => {
    await expect(page.getByRole('row').filter({hasText: lastName})).toHaveCount(0);
});
