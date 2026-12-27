import {expect, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {expectActing, personas, type Persona} from '../support/personas';
import {heading, menuEntry} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const backLink = (page: Page, origin: string) => page.getByRole('link', {name: `← ${origin}`, exact: true});

Given('{persona} has opened coordinator {persona} from event {name}', async ({page, currentRole, apiAs}, persona: Persona, coordinator: Persona, event: string) => {
    expectActing(currentRole, persona);
    await expect(heading(page, event)).toBeVisible();
    const {firstName, lastName} = await memberIdentity(apiAs(personas[coordinator]));
    const fullName = new RegExp(`${firstName} ${lastName}`);
    await page.getByRole('link', {name: fullName}).click();
    await expect(heading(page, fullName)).toBeVisible();
});

When('{persona} returns by the back links {name} and then {string}', async ({page, currentRole}, persona: Persona, first: string, second: string) => {
    expectActing(currentRole, persona);
    await backLink(page, first).click();
    await expect(heading(page, first)).toBeVisible();
    await backLink(page, second).click();
});

When('{persona} opens the application', async ({actAs}, persona: Persona) => {
    await actAs(persona);
});

Then('the main menu offers:', async ({page}, items: DataTable) => {
    for (const [item] of items.raw()) {
        await expect(menuEntry(page, item)).toBeVisible();
    }
});

Then('the main menu does not offer:', async ({page}, items: DataTable) => {
    for (const [item] of items.raw()) {
        await expect(menuEntry(page, item)).toHaveCount(0);
    }
});

Then('the settings page is shown', async ({page}) => {
    await expect(heading(page, 'Nastavení')).toBeVisible();
});
