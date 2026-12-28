import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {acceptInvitationToFreeGroup, createFreeGroup, freeGroupPath, inviteToFreeGroup, promoteToFreeGroupOwner} from '../support/freeGroupsApi';
import {memberIdentity} from '../support/halApi';
import {eventually, openFeed} from '../support/notificationsPages';
import {personas, type Persona} from '../support/personas';
import {action, fill, heading, openFromMenu, submit, confirmDialog} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const GROUPS_MENU = 'Skupiny';

const listedGroup = (page: Page, groupName: string) =>
    page.getByRole('button').filter({has: page.getByRole('cell')}).filter({hasText: groupName});

const ownersSection = (page: Page) => heading(page, 'SPRÁVCI').locator('xpath=../..');
const membersSection = (page: Page) => heading(page, 'ČLENOVÉ').locator('xpath=../..');

const openGroupsFromMenu = async (page: Page) => {
    await openFromMenu(page, GROUPS_MENU);
    await expect(heading(page, 'Moje skupiny')).toBeVisible();
};

Given('{persona} owns the free group {name}', async ({apiAs, freeGroups}, owner: Persona, name: string) => {
    freeGroups[name] = await createFreeGroup(apiAs(personas[owner]), name);
});

Given('{persona} owns the free group {name} delegating registrations', async ({apiAs, freeGroups}, owner: Persona, name: string) => {
    freeGroups[name] = await createFreeGroup(apiAs(personas[owner]), name, ['EVENTS:REGISTER_MEMBER']);
});

Given('{persona} has invited {persona} to the free group {name}', async ({apiAs, freeGroups}, owner: Persona, invitee: Persona, name: string) => {
    await inviteToFreeGroup(apiAs(personas[owner]), freeGroupPath(freeGroups, name), [apiAs(personas[invitee])]);
});

Given('{persona} has accepted the invitation to the free group {name}', async ({apiAs}, invitee: Persona, name: string) => {
    await acceptInvitationToFreeGroup(apiAs(personas[invitee]), name);
});

Given('{persona} is a member of the free group {name}', async ({apiAs, freeGroups}, member: Persona, name: string) => {
    await inviteToFreeGroup(apiAs('admin'), freeGroupPath(freeGroups, name), [apiAs(personas[member])]);
    await acceptInvitationToFreeGroup(apiAs(personas[member]), name);
});

Given('{persona} is a co-owner of the free group {name}', async ({apiAs, freeGroups}, member: Persona, name: string) => {
    const path = freeGroupPath(freeGroups, name);
    await inviteToFreeGroup(apiAs('admin'), path, [apiAs(personas[member])]);
    await acceptInvitationToFreeGroup(apiAs(personas[member]), name);
    await promoteToFreeGroupOwner(apiAs('admin'), path, apiAs(personas[member]));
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

When('{persona} rejects the invitation to the free group {name} with the reason {string}', async ({page, actAs}, invitee: Persona, name: string, reason: string) => {
    await actAs(invitee);
    await openGroupsFromMenu(page);
    await expect(page.getByRole('cell', {name: new RegExp(name)})).toBeVisible();
    await action(page.getByRole('row').filter({hasText: name}), 'Odmítnout').click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await fill(page, 'Důvod odmítnutí (volitelné)', reason);
    await confirmDialog(page, 'Odmítnout pozvánku');
});

When('{persona} leaves the free group {name} with the reason {string}', async ({page, actAs}, member: Persona, name: string, reason: string) => {
    await actAs(member);
    await openGroupsFromMenu(page);
    await listedGroup(page, name).click();
    await expect(heading(page, name)).toBeVisible();
    await action(page, 'Opustit skupinu').click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await fill(page, 'Důvod odchodu (volitelné)', reason);
    await confirmDialog(page, 'Opustit skupinu');
});

Then('{persona} is notified that {persona} left the free group {name} with the reason {string}', async ({page, actAs}, owner: Persona, _member: Persona, name: string, reason: string) => {
    await actAs(owner);
    await openFeed(page);
    await eventually(page, () => expect(page.getByRole('listitem').filter({hasText: `Odchod ze skupiny ${name}`}).filter({hasText: reason}).first()).toBeVisible());
});

Then('{persona} is notified that {persona} rejected the invitation to the free group {name} with the reason {string}', async ({page, actAs}, inviter: Persona, _invitee: Persona, name: string, reason: string) => {
    await actAs(inviter);
    await openFeed(page);
    await eventually(page, () => expect(page.getByRole('listitem').filter({hasText: `Pozvánka do skupiny ${name} odmítnuta`}).filter({hasText: reason}).first()).toBeVisible());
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

When('{persona} returns {persona} to the members of the free group {name}', async ({page, actAs, apiAs}, owner: Persona, coOwner: Persona, name: string) => {
    await actAs(owner);
    await openGroupsFromMenu(page);
    await listedGroup(page, name).click();
    await expect(heading(page, name)).toBeVisible();
    const {firstName, lastName} = await memberIdentity(apiAs(personas[coOwner]));
    const ownerRow = ownersSection(page).locator('dl > *').filter({hasText: `${firstName} ${lastName}`});
    await action(ownerRow, 'Vrátit mezi členy').click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await confirmDialog(page, 'Vrátit mezi členy');
});

Then('{persona} is listed among the members of the free group {name}, not among the owners', async ({page, apiAs}, member: Persona, name: string) => {
    await expect(heading(page, name)).toBeVisible();
    const {firstName, lastName} = await memberIdentity(apiAs(personas[member]));
    const fullName = `${firstName} ${lastName}`;
    await expect(membersSection(page).getByText(fullName)).toBeVisible();
    await expect(ownersSection(page).getByText(fullName)).toHaveCount(0);
});
