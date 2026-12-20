import {expect, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {createOpenEvent, registerForEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {assignLevel, firstPublishedLevelName, withdrawChoice} from '../support/membershipFeesApi';
import {personas, type Persona} from '../support/personas';
import {click, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const registrations = (page: Page) => page.getByRole('table').filter({hasText: 'Příjmení'});

Given('event {name} coordinated by {persona} is open for registration with accommodation of {int} bed(s) and {int} substitute(s)',
    async ({apiAs}, name: string, coordinator: Persona, accommodationCapacity: number, accommodationSubstitutes: number) => {
        const {id} = await memberIdentity(apiAs(personas[coordinator]));
        await createOpenEvent(apiAs('admin'), name, {coordinators: [id], accommodationCapacity, accommodationSubstitutes});
    });

// Earlier campaign scenarios leave members sanctioned, which blocks new registrations; see the same lift in shared-transport.steps.ts.
Given('{persona} has asked for accommodation at event {name}', async ({apiAs, feeState}, persona: Persona, name: string) => {
    const admin = apiAs('admin');
    const member = apiAs(personas[persona]);
    await assignLevel(admin, await memberIdentity(member), feeState, await firstPublishedLevelName(admin, feeState));
    await registerForEvent(member, name, {wantsAccommodation: true});
    await withdrawChoice(member);
});

When('{persona} registers for event {name} in category {string} asking for accommodation',
    async ({page, actAs}, persona: Persona, name: string, category: string) => {
        await actAs(persona);
        await openEvent(page, name);
        await click(page, 'Přihlásit se');
        await select(page, 'Kategorie', category);
        const dialog = page.getByRole('dialog');
        await dialog.getByText('Chci využít společné ubytování', {exact: true}).click();
        await expect(dialog.getByRole('checkbox', {name: 'Chci využít společné ubytování'})).toBeChecked();
        await submit(page, 'Potvrdit přihlášku');
    });

Then('{persona} sees these accommodation statuses in the registrations of event {name}:', async ({page, actAs, apiAs}, observer: Persona, name: string, table: DataTable) => {
    await actAs(observer);
    await openEvent(page, name);
    await expect(registrations(page).locator('tbody tr').first()).toBeVisible();
    for (const {member, accommodation} of table.hashes()) {
        const {firstName, lastName} = await memberIdentity(apiAs(personas[member as Persona]));
        const row = registrations(page).getByRole('row').filter({hasText: lastName}).filter({hasText: firstName});
        await expect(row.getByTestId('accommodation-status'), `${member}'s accommodation status`).toHaveText(accommodation);
    }
});
