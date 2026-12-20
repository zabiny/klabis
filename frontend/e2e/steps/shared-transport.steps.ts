import {expect, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {createOpenEvent, registerForEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {assignLevel, firstPublishedLevelName, withdrawChoice} from '../support/membershipFeesApi';
import {personas, type Persona} from '../support/personas';
import {action, click, fill, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const registrations = (page: Page) => page.getByRole('table').filter({hasText: 'Příjmení'});

Given('event {name} is open for registration with shared transport of {int} seat(s) and {int} substitute(s)',
    async ({apiAs}, name: string, busCapacity: number, busSubstitutes: number) => {
        await createOpenEvent(apiAs('admin'), name, {busCapacity, busSubstitutes});
    });

Given('event {name} is open for registration with combined transport of {int} bus seat(s) and {int} substitute(s)',
    async ({apiAs}, name: string, busCapacity: number, busSubstitutes: number) => {
        await createOpenEvent(apiAs('admin'), name, {transportMode: 'COMBINED', busCapacity, busSubstitutes});
    });

// Earlier campaign scenarios leave members sanctioned, which blocks new registrations; see the same lift in events.steps.ts.
Given('{persona} has asked for shared transport to event {name}', async ({apiAs, feeState}, persona: Persona, name: string) => {
    const admin = apiAs('admin');
    const member = apiAs(personas[persona]);
    await assignLevel(admin, await memberIdentity(member), feeState, await firstPublishedLevelName(admin, feeState));
    await registerForEvent(member, name, {wantsTransport: true});
    await withdrawChoice(member);
});

When('{persona} gives up shared transport in her registration for event {name}', async ({page, actAs, apiAs}, persona: Persona, name: string) => {
    const {firstName, lastName} = await memberIdentity(apiAs(personas[persona]));
    await actAs(persona);
    await openEvent(page, name);
    const row = registrations(page).getByRole('row').filter({hasText: lastName}).filter({hasText: firstName});
    await expect(row).toBeVisible();
    await action(row, 'Upravit přihlášku').first().click();
    const dialog = page.getByRole('dialog');
    await dialog.getByText('Chci využít společnou dopravu', {exact: true}).click();
    await expect(dialog.getByRole('checkbox', {name: 'Chci využít společnou dopravu'})).not.toBeChecked();
    await submit(page, 'Uložit změny');
});

When('{persona} registers for event {name} in category {string} offering a car with {int} seats',
    async ({page, actAs}, persona: Persona, name: string, category: string, seats: number) => {
        await actAs(persona);
        await openEvent(page, name);
        await click(page, 'Přihlásit se');
        await select(page, 'Kategorie', category);
        await page.getByRole('radio', {name: 'Nabízím volná místa v autě'}).check();
        await fill(page, 'Počet nabízených míst v autě', String(seats));
        await submit(page, 'Potvrdit přihlášku');
    });

When('{persona} takes a seat in the car of {persona} at event {name}', async ({page, actAs, apiAs}, passenger: Persona, driver: Persona, name: string) => {
    const {lastName} = await memberIdentity(apiAs(personas[driver]));
    await actAs(passenger);
    await openEvent(page, name);
    await page.getByRole('tab', {name: 'Doprava'}).click();
    const car = page.locator('[data-testid^="transport-car-"]').filter({hasText: lastName});
    await action(car, 'Přisednout').click();
    const dialog = page.getByRole('dialog');
    await dialog.getByLabel(/^Člen/).selectOption({index: 1});
    await submit(page);
});

Then('{persona} sees {persona} in the car of {persona} in the registrations of event {name}',
    async ({page, actAs, apiAs}, observer: Persona, passenger: Persona, driver: Persona, name: string) => {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[passenger]));
        const driverIdentity = await memberIdentity(apiAs(personas[driver]));
        await actAs(observer);
        await openEvent(page, name);
        await expect(registrations(page).locator('tbody tr').first()).toBeVisible();
        const row = registrations(page).getByRole('row').filter({hasText: lastName}).filter({hasText: firstName});
        await expect(row).toContainText(`(auto: ${driverIdentity.firstName} ${driverIdentity.lastName})`);
    });

Then('{persona} sees these shared transport statuses in the registrations of event {name}:', async ({page, actAs, apiAs}, observer: Persona, name: string, table: DataTable) => {
    await actAs(observer);
    await openEvent(page, name);
    await expect(registrations(page).locator('tbody tr').first()).toBeVisible();
    for (const {member, transport} of table.hashes()) {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[member as Persona]));
        const row = registrations(page).getByRole('row').filter({hasText: lastName}).filter({hasText: firstName});
        await expect(row, `${member}'s transport status`).toContainText(`(${transport})`);
    }
});
