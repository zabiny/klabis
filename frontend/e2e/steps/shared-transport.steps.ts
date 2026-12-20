import {expect, type Locator, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {createOpenEvent, registerForEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {assignLevel, firstPublishedLevelName, withdrawChoice} from '../support/membershipFeesApi';
import {personas, type Persona} from '../support/personas';
import {action, click, fill, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const openTransportTab = async (page: Page, name: string) => {
    await openEvent(page, name);
    await page.getByRole('tab', {name: 'Doprava', exact: true}).click();
    await expect(page.getByTestId('transport-bus').or(page.getByTestId('transport-unplaced')).or(page.locator('[data-testid^="transport-car-"]')).first()).toBeVisible();
};

const byFullName = (scope: Locator, firstName: string, lastName: string) =>
    scope.filter({hasText: lastName}).filter({hasText: firstName});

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

When('{persona} gives up shared transport in her registration for event {name}', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openEvent(page, name);
    await action(page.getByTestId('own-registration').first(), 'Upravit přihlášku').click();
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
    await openTransportTab(page, name);
    const car = page.locator('[data-testid^="transport-car-"]').filter({hasText: lastName});
    await action(car, 'Přisednout').click();
    const dialog = page.getByRole('dialog');
    await dialog.getByLabel(/^Člen/).selectOption({index: 1});
    await submit(page);
});

Then('{persona} sees {persona} in the car of {persona} in the transport of event {name}',
    async ({page, actAs, apiAs}, observer: Persona, passenger: Persona, driver: Persona, name: string) => {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[passenger]));
        const driverIdentity = await memberIdentity(apiAs(personas[driver]));
        await actAs(observer);
        await openTransportTab(page, name);
        const car = byFullName(page.locator('[data-testid^="transport-car-"]'), driverIdentity.firstName, driverIdentity.lastName);
        await expect(byFullName(car.getByRole('listitem'), firstName, lastName)).toBeVisible();
    });

Then('{persona} sees these members in the transport of event {name}:', async ({page, actAs, apiAs}, observer: Persona, name: string, table: DataTable) => {
    await actAs(observer);
    await openTransportTab(page, name);
    for (const {member, transport} of table.hashes()) {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[member as Persona]));
        const scope = transport === 'v autobuse'
            ? page.getByTestId('transport-bus')
            : page.getByTestId('transport-unplaced');
        const row = byFullName(scope.getByRole('listitem'), firstName, lastName);
        await expect(row, `${member} in the transport`).toBeVisible();
        if (transport !== 'v autobuse') await expect(row, `${member}'s transport status`).toContainText(transport);
    }
});
