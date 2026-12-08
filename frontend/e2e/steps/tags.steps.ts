import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {createTrainingGroup, uniqueGroupAge} from '../support/membersApi';
import {personas, type Persona} from '../support/personas';
import {roles} from '../support/roles';
import {click, fill, heading, openFromMenu, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const openTrainingGroup = async (page: Page, name: string) => {
    await openFromMenu(page, 'Tréninkové skupiny');
    await page.getByRole('button', {name: /^Row \d+$/}).filter({has: page.getByRole('cell', {name, exact: true})}).click();
    await expect(heading(page, name)).toBeVisible();
};

const tagRow = (page: Page, name: string) =>
    page.getByRole('row').filter({has: page.getByRole('cell', {name, exact: true})});

// Tags are listed by name and the list is paged, so the newest run's tags (largest names) are brought to the first page.
const sortedByNameDescending = async (page: Page) => {
    const sort = page.getByRole('button', {name: /^Sort by Název/});
    await expect(sort).toBeVisible();
    for (let attempt = 0; attempt < 2 && (await sort.getAttribute('aria-sort')) !== 'descending'; attempt++) {
        await sort.click();
    }
    await expect(sort).toHaveAttribute('aria-sort', 'descending');
};

Given('training group {name} exists', async ({apiAs}, name: string) => {
    const admin = apiAs('admin');
    await createTrainingGroup(admin, name, `/api/members/${(await memberIdentity(admin)).id}`);
});

Given('{persona} trains training group {name}', async ({apiAs, trainedGroups}, persona: Persona, name: string) => {
    const admin = apiAs('admin');
    const trainer = await memberIdentity(apiAs(personas[persona]));
    trainedGroups.deleteAfterScenario(await createTrainingGroup(admin, name, `/api/members/${trainer.id}`));
});

When('{persona} creates training group {name} with trainer {name}', async ({page, actAs}, persona: Persona, name: string, trainer: string) => {
    const age = String(uniqueGroupAge());
    await actAs(persona);
    await openFromMenu(page, 'Tréninkové skupiny');
    await click(page, 'Vytvořit tréninkovou skupinu');
    await fill(page, 'Název', name);
    const trainerOption = page.getByLabel(/^Trenér ?\*?$/).locator('option', {hasText: trainer});
    await select(page, 'Trenér', (await trainerOption.textContent())!);
    await fill(page, 'Min. věk', age);
    await fill(page, 'Max. věk', age);
    await submit(page);
});

When('{persona} renames training group {name} to {name}', async ({page, actAs}, persona: Persona, name: string, newName: string) => {
    await actAs(persona);
    await openTrainingGroup(page, name);
    await click(page, 'Upravit skupinu');
    await fill(page, 'Název', newName);
    await select(page, 'trainers.0', `Jan Novák (${roles.admin.user})`);
    await submit(page, 'Uložit změny');
    await expect(heading(page, newName)).toBeVisible();
});

When('{persona} opens the tag list', async ({page, actAs}, persona: Persona) => {
    await actAs(persona);
    await openFromMenu(page, 'Štítky');
});

Then('the tag list is shown', async ({page}) => {
    await expect(heading(page, 'Štítky')).toBeVisible();
});

Then('the tag list lists {name} from the source {string} attachable to {string} and {string}', async ({page}, name: string, source: string, first: string, second: string) => {
    await openFromMenu(page, 'Štítky');
    await expect(heading(page, 'Štítky')).toBeVisible();
    await sortedByNameDescending(page);
    const row = tagRow(page, name);
    await expect(row).toBeVisible();
    await expect(row.getByRole('cell', {name: source, exact: true})).toBeVisible();
    await expect(row.getByRole('cell', {name: `${first}, ${second}`, exact: true})).toBeVisible();
});

Then('the tag list does not list {name}', async ({page}, name: string) => {
    await openFromMenu(page, 'Štítky');
    await expect(heading(page, 'Štítky')).toBeVisible();
    await sortedByNameDescending(page);
    await expect(page.getByRole('row').filter({has: page.getByRole('cell', {name: 'Tréninková skupina'})}).first()).toBeVisible();
    await expect(tagRow(page, name)).toHaveCount(0);
});

Then('the tag list offers no action to create, rename or delete a tag', async ({page}) => {
    await expect(heading(page, 'Štítky')).toBeVisible();
    await expect(page.getByRole('row').filter({has: page.getByRole('cell', {name: 'Tréninková skupina'})}).first()).toBeVisible();
    const main = page.getByRole('main');
    for (const label of [/vytvořit/i, /přidat/i, /upravit/i, /přejmenovat/i, /smazat/i, /odstranit/i]) {
        await expect(main.getByRole('button', {name: label})).toHaveCount(0);
        await expect(main.getByRole('link', {name: label})).toHaveCount(0);
    }
});

When('{persona} deletes training group {name}', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openTrainingGroup(page, name);
    await click(page, 'Smazat tréninkovou skupinu');
    await submit(page);
});
