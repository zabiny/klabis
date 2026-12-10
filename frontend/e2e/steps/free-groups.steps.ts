import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {createFreeGroup, freeGroupPath, inviteToFreeGroup} from '../support/freeGroupsApi';
import {memberIdentity} from '../support/halApi';
import {eventually, openFeed} from '../support/notificationsPages';
import {personas, type Persona} from '../support/personas';
import {action, heading, openFromMenu, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const GROUPS_MENU = 'Skupiny';

const listedGroup = (page: Page, groupName: string) =>
    page.getByRole('button', {name: /^Row \d+$/}).filter({hasText: groupName});

const openGroupsFromMenu = async (page: Page) => {
    await openFromMenu(page, GROUPS_MENU);
    await expect(heading(page, 'Moje skupiny')).toBeVisible();
};

Given('{persona} owns the free group {name}', async ({apiAs, freeGroups}, owner: Persona, name: string) => {
    freeGroups[name] = await createFreeGroup(apiAs(personas[owner]), name);
});

Given('{persona} has invited {persona} to the free group {name}', async ({apiAs, freeGroups}, owner: Persona, invitee: Persona, name: string) => {
    await inviteToFreeGroup(apiAs(personas[owner]), freeGroupPath(freeGroups, name), [apiAs(personas[invitee])]);
});

When('{persona} invites {persona} and {persona} to the free group {name}', async ({page, actAs, apiAs}, owner: Persona, first: Persona, second: Persona, name: string) => {
    await actAs(owner);
    await openGroupsFromMenu(page);
    await listedGroup(page, name).click();
    await expect(heading(page, name)).toBeVisible();
    await action(page, 'Pozvat člena').click();
    const pickers = page.getByRole('dialog').getByRole('combobox');
    for (const [index, invitee] of [first, second].entries()) {
        const {firstName, lastName, registrationNumber} = await memberIdentity(apiAs(personas[invitee]));
        await action(page, 'Přidat').click();
        await expect(pickers).toHaveCount(index + 1);
        await pickers.nth(index).selectOption({label: `${firstName} ${lastName} (${registrationNumber})`});
    }
    await submit(page);
});

Then('{persona} is notified about the invitation to the free group {name}', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openFeed(page);
    await eventually(page, () => expect(page.getByRole('listitem').filter({hasText: `Pozvánka do skupiny ${name}`}).first()).toBeVisible());
});

Then('{persona} sees the invitation to the free group {name} on the group list', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openGroupsFromMenu(page);
    await expect(page.getByRole('heading', {name: 'ČEKAJÍCÍ POZVÁNKY'})).toBeVisible();
    await expect(page.getByRole('cell', {name: new RegExp(name)})).toBeVisible();
});
