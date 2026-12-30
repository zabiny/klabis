import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {createOpenEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {REGISTERED_FIRST_NAME} from '../support/membersApi';
import {expectActing, personas, type Persona} from '../support/personas';
import {click, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const managedRow = (page: Page, fullName: string) =>
    page.getByRole('row').filter({has: page.getByRole('checkbox', {name: new RegExp(`^(Vybrat ${fullName}|${fullName} je přihlášen)$`)})});

const registerThroughManagement = async (page: Page, fullName: string, category?: string) => {
    const row = managedRow(page, fullName);
    await row.getByRole('checkbox', {name: `Vybrat ${fullName}`}).check();
    if (category) await row.getByLabel('Kategorie').selectOption({label: category});
    await submit(page, 'Uložit');
};

Given('{persona} coordinates event {name} with registration deadline {day} and event date {day}',
    async ({apiAs}, persona: Persona, name: string, registrationDeadline: string, eventDate: string) => {
        const {id} = await memberIdentity(apiAs(personas[persona]));
        await createOpenEvent(apiAs('admin'), name, {coordinators: [id], registrationDeadline, eventDate});
    });

When('{persona} registers minor {string} for event {name} in category {string} through the registration management',
    async ({page, actAs, minorChoices}, persona: Persona, minor: string, name: string, category: string) => {
        await actAs(persona);
        await openEvent(page, name);
        await click(page, 'Správa přihlášek');
        await registerThroughManagement(page, minor, category);
        minorChoices.withdrawAfterScenario(persona, minor);
    });

When('{persona} registers {persona} for event {name} in category {string} through the registration management',
    async ({page, actAs, apiAs}, manager: Persona, member: Persona, name: string, category: string) => {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[member]));
        await actAs(manager);
        await openEvent(page, name);
        await click(page, 'Správa přihlášek');
        await registerThroughManagement(page, `${firstName} ${lastName}`, category);
    });

const openManagement = async (page: Page, name: string) => {
    await openEvent(page, name);
    await click(page, 'Správa přihlášek');
};

const openRegisteredList = async (page: Page, name: string) => {
    await openEvent(page, name);
    await click(page, 'Seznam přihlášených');
};

const registeredListRow = (page: Page, lastName: string) =>
    page.getByRole('row').filter({has: page.getByRole('cell', {name: lastName, exact: true})});

When('{persona} registers member {name} for event {name} through the registration management',
    async ({page, actAs}, manager: Persona, lastName: string, name: string) => {
        await actAs(manager);
        await openManagement(page, name);
        await registerThroughManagement(page, `${REGISTERED_FIRST_NAME} ${lastName}`);
    });

When('{persona} registers member {name} for event {name} in category {string} through the registration management',
    async ({page, actAs}, manager: Persona, lastName: string, name: string, category: string) => {
        await actAs(manager);
        await openManagement(page, name);
        await registerThroughManagement(page, `${REGISTERED_FIRST_NAME} ${lastName}`, category);
    });

Then('the registration management of {persona} has no {string} column',
    async ({page, currentRole}, manager: Persona, column: string) => {
        expectActing(currentRole, manager);
        // Anchor on the saved row: the columns follow the templates of the reloaded rows.
        await expect(page.getByRole('checkbox', {name: / je přihlášen$/})).toBeVisible();
        await expect(page.getByRole('columnheader', {name: 'Příjmení', exact: true})).toBeVisible();
        await expect(page.getByRole('columnheader', {name: column, exact: true})).toHaveCount(0);
    });

Then('member {name} is on the list of registered members of event {name} as seen by {persona}',
    async ({page, actAs}, lastName: string, name: string, observer: Persona) => {
        await actAs(observer);
        await openRegisteredList(page, name);
        await expect(registeredListRow(page, lastName)).toBeVisible();
    });

Then('the registration of member {name} for event {name} has no SI card number as seen by {persona}',
    async ({page, actAs}, lastName: string, name: string, observer: Persona) => {
        await actAs(observer);
        await openRegisteredList(page, name);
        const row = registeredListRow(page, lastName);
        await expect(row).toBeVisible();
        const headers = await page.getByRole('columnheader').allInnerTexts();
        const siColumn = headers.findIndex((header) => header.trim().toLocaleLowerCase('cs') === 'si čip');
        expect(siColumn, 'the list of registered members has an SI card column').toBeGreaterThanOrEqual(0);
        await expect(row.getByRole('cell').nth(siColumn)).toHaveText('');
    });

When('{persona} narrows the registration management of event {name} to the group {name}',
    async ({page, actAs}, persona: Persona, name: string, group: string) => {
        await actAs(persona);
        await openEvent(page, name);
        await click(page, 'Správa přihlášek');
        await page.getByLabel('Skupiny', {exact: true}).selectOption({label: group});
    });

Then('the registration management of {persona} lists {persona} but not minor {string}',
    async ({page, apiAs, currentRole}, manager: Persona, member: Persona, minor: string) => {
        expectActing(currentRole, manager);
        const {firstName, lastName} = await memberIdentity(apiAs(personas[member]));
        await expect(managedRow(page, `${firstName} ${lastName}`)).toBeVisible();
        await expect(managedRow(page, minor)).toHaveCount(0);
    });
