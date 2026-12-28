import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {localIsoDate} from '../support/dates';
import {closeRegistrations, registerForEvent} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {assignLevel, firstPublishedLevelName, withdrawChoice} from '../support/membershipFeesApi';
import {personas, type Persona} from '../support/personas';
import {action, confirmDialog} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const registrationRow = (page: Page, firstName: string, lastName: string) =>
    page.getByRole('table').filter({hasText: 'Příjmení'}).getByRole('row')
        .filter({hasText: lastName}).filter({hasText: firstName});

const excuse = async (page: Page, name: string, owner: {firstName: string; lastName: string}, reason: string) => {
    await openEvent(page, name);
    const row = registrationRow(page, owner.firstName, owner.lastName);
    await expect(row).toBeVisible();
    await action(row, 'Omluvit').click();
    await page.getByRole('dialog').getByLabel(/^Důvod omluvy/).fill(reason);
    await confirmDialog(page, 'Omluvit');
};

// Earlier campaign scenarios leave members sanctioned, which blocks new registrations; see the same lift in events.steps.ts.
Given('{persona} is registered for event {name}', async ({apiAs, feeState}, persona: Persona, name: string) => {
    const admin = apiAs('admin');
    const member = apiAs(personas[persona]);
    await assignLevel(admin, await memberIdentity(member), feeState, await firstPublishedLevelName(admin, feeState));
    await registerForEvent(member, name);
    await withdrawChoice(member);
});

Given('the registration deadline of event {name} has passed', async ({apiAs}, name: string) => {
    await closeRegistrations(apiAs('admin'), name);
});

Given('event {name} takes place today and its registrations are closed', async ({apiAs}, name: string) => {
    await closeRegistrations(apiAs('admin'), name, {eventDate: localIsoDate(0)});
});

Given('{persona} has excused herself from event {name} with the reason {string}', async ({page, actAs, apiAs}, persona: Persona, name: string, reason: string) => {
    await actAs(persona);
    await excuse(page, name, await memberIdentity(apiAs(personas[persona])), reason);
});

When('{persona} excuses herself from event {name} with the reason {string}', async ({page, actAs, apiAs}, persona: Persona, name: string, reason: string) => {
    await actAs(persona);
    await excuse(page, name, await memberIdentity(apiAs(personas[persona])), reason);
});

Then('the registration of {persona} for event {name} is marked {string}', async ({page, apiAs}, persona: Persona, name: string, flag: string) => {
    const {firstName, lastName} = await memberIdentity(apiAs(personas[persona]));
    await openEvent(page, name);
    await expect(registrationRow(page, firstName, lastName).getByText(flag, {exact: true})).toBeVisible();
});

Then('the registration of {persona} is flagged {string} without the reason {string}', async ({page, apiAs}, persona: Persona, flag: string, reason: string) => {
    const {firstName, lastName} = await memberIdentity(apiAs(personas[persona]));
    const row = registrationRow(page, firstName, lastName);
    await expect(row.getByText(flag, {exact: true})).toBeVisible();
    await expect(row.getByText(reason)).toHaveCount(0);
});

const openRollCall = async (page: Page, name: string) => {
    await openEvent(page, name);
    await action(page, 'Prezenčka').first().click();
    await expect(page.getByRole('heading', {name: 'Prezenčka', exact: true})).toBeVisible();
};

When('{persona} checks {persona} in the roll-call of event {name}', async ({page, actAs, apiAs}, coordinator: Persona, member: Persona, name: string) => {
    const {firstName, lastName} = await memberIdentity(apiAs(personas[member]));
    await actAs(coordinator);
    await openRollCall(page, name);
    const saved = page.waitForResponse((response) => response.url().includes('/api/') && response.request().method() === 'PUT');
    await page.getByRole('checkbox', {name: `Přítomen: ${firstName} ${lastName}`}).check();
    expect((await saved).ok()).toBe(true);
});

Then('the roll-call of event {name} shows {persona} checked', async ({page, apiAs}, name: string, member: Persona) => {
    const {firstName, lastName} = await memberIdentity(apiAs(personas[member]));
    await openRollCall(page, name);
    await expect(page.getByRole('checkbox', {name: `Přítomen: ${firstName} ${lastName}`})).toBeChecked();
});
