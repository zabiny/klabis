import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {createOpenEvent, registerForEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {assignLevel, firstPublishedLevelName, withdrawChoice} from '../support/membershipFeesApi';
import {personas, type Persona} from '../support/personas';
import {action, dismissDialogs, fill, select, submit} from '../support/ui';
import {expectRegisteredIn, openRegistration} from './events.steps';

const {Given, When, Then} = createBdd(test);

const ownRegistration = (page: Page) => page.getByTestId('own-registration');

const editForm = (page: Page) => page.getByRole('dialog').getByTestId('event-registration-form');

const siCardField = (page: Page) => editForm(page).getByRole('textbox', {name: /^SI čip/});

const openOwnEditForm = async (page: Page) => {
    await action(ownRegistration(page), 'Upravit přihlášku').click();
    await expect(siCardField(page)).toBeVisible();
};

Given('event {name} using SI cards is open for registration in categories {string}', async ({apiAs}, name: string, categories: string) => {
    await createOpenEvent(apiAs('admin'), name, {siUsage: 'OPTIONAL', categories: categories.split(',').map((category) => category.trim())});
});

// Earlier campaign scenarios leave members sanctioned, which blocks new registrations; see the same lift in events.steps.ts.
Given('{persona} is registered for event {name} in category {string} with SI card number {string}',
    async ({apiAs, feeState}, persona: Persona, name: string, category: string, siCardNumber: string) => {
        const admin = apiAs('admin');
        const member = apiAs(personas[persona]);
        await assignLevel(admin, await memberIdentity(member), feeState, await firstPublishedLevelName(admin, feeState));
        await registerForEvent(member, name, {category, siCardNumber});
        await withdrawChoice(member);
    });

Given('{persona} has the edit form of her registration for event {name} open', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openEvent(page, name);
    await openOwnEditForm(page);
});

Given('{persona} has meanwhile changed the category of {persona}\'s registration for event {name} to {string}',
    async ({apiAs, openSecondBrowser}, editor: Persona, owner: Persona, name: string, category: string) => {
        const identity = await memberIdentity(apiAs(personas[owner]));
        const page = await openSecondBrowser(editor);
        await openRegistration(page, name, identity);
        await select(page, 'Kategorie', category);
        expect((await submit(page, 'Uložit změny')).ok()).toBe(true);
    });

Given('saving SI card number {string} in the open form is refused because somebody else changed the data',
    async ({page}, siCardNumber: string) => {
        await fill(page, 'SI čip', siCardNumber);
        expect((await submit(page, 'Uložit změny')).status()).toBe(412);
        await expect(page.getByRole('dialog').getByText('Data mezitím změnil někdo jiný.')).toBeVisible();
        await expect(siCardField(page)).toHaveValue(siCardNumber);
    });

When('{persona} opens the edit form again and saves SI card number {string}',
    async ({page, currentRole, reopenedForm}, persona: Persona, siCardNumber: string) => {
        expect(currentRole.value).toBe(personas[persona]);
        await dismissDialogs(page);
        await openOwnEditForm(page);
        reopenedForm.category = (await editForm(page).getByLabel(/^Kategorie/).locator('option:checked').textContent())?.trim();
        reopenedForm.siCardNumber = await siCardField(page).inputValue();
        await fill(page, 'SI čip', siCardNumber);
        await submit(page, 'Uložit změny');
    });

Then('the form opened again offered category {string} and SI card number {string}',
    async ({reopenedForm}, category: string, siCardNumber: string) => {
        expect(reopenedForm).toEqual({category, siCardNumber});
    });

Then('{persona}\'s registration for event {name} has category {string} and SI card number {string}',
    async ({page, actAs, apiAs}, persona: Persona, name: string, category: string, siCardNumber: string) => {
        const owner = await memberIdentity(apiAs(personas[persona]));
        await actAs(persona);
        await expectRegisteredIn(page, name, owner, category);
        await expect(ownRegistration(page).getByText(siCardNumber, {exact: true})).toBeVisible();
    });
