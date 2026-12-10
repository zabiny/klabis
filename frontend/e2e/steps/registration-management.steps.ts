import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {createOpenEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {personas, type Persona} from '../support/personas';
import {click, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const managedRow = (page: Page, fullName: string) =>
    page.getByRole('row').filter({has: page.getByRole('checkbox', {name: new RegExp(`^(Vybrat ${fullName}|${fullName} je přihlášen)$`)})});

const registerThroughManagement = async (page: Page, fullName: string, category: string) => {
    const row = managedRow(page, fullName);
    await row.getByRole('checkbox', {name: `Vybrat ${fullName}`}).check();
    await row.getByLabel('Kategorie').selectOption({label: category});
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

Then('the registration management warns that the registration deadline has passed', async ({page}) => {
    await expect(page.getByText('Uzávěrka přihlášek už uplynula')).toBeVisible();
});

