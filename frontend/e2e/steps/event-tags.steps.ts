import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {eventAppPath} from '../support/eventsApi';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {expectActing, personas, type Persona} from '../support/personas';
import {attachEventTags} from '../support/tagsApi';
import {click, heading, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const tagsRow = (page: Page) => page.locator('dt', {hasText: /^Štítky$/}).locator('xpath=following-sibling::dd[1]');

const tagDialog = (page: Page) => page.getByRole('dialog');

const openTagEditing = async (page: Page, name: string) => {
    await openEvent(page, name);
    await click(page, 'Upravit štítky');
    await expect(tagDialog(page).getByRole('checkbox').first()).toBeVisible();
};

const saveTags = async (page: Page) => {
    await submit(page, 'Odeslat');
};

const expectTags = async (page: Page, names: string[]) => {
    await expect(tagsRow(page)).toBeVisible();
    await expect(tagsRow(page).locator('span')).toHaveText(names);
};

Given('event {name} is tagged with {name}', async ({apiAs}, event: string, tag: string) => {
    const admin = apiAs('admin');
    await attachEventTags(admin, (await eventAppPath(admin, event)).split('/').pop()!, [tag]);
});

Given('event {name} is tagged with {name} and {name}', async ({apiAs}, event: string, first: string, second: string) => {
    const admin = apiAs('admin');
    await attachEventTags(admin, (await eventAppPath(admin, event)).split('/').pop()!, [first, second]);
});

When('{persona} tags event {name} with {name}', async ({page, actAs}, persona: Persona, event: string, tag: string) => {
    await actAs(persona);
    await openTagEditing(page, event);
    await tagDialog(page).getByRole('checkbox', {name: tag, exact: true}).check();
    await saveTags(page);
});

When('{persona} removes the tag {name} from event {name}', async ({page, actAs}, persona: Persona, tag: string, event: string) => {
    await actAs(persona);
    await openTagEditing(page, event);
    await tagDialog(page).getByRole('checkbox', {name: tag, exact: true}).uncheck();
    await saveTags(page);
});

When('{persona} opens the tag editing of event {name}', async ({page, actAs}, persona: Persona, event: string) => {
    await actAs(persona);
    await openTagEditing(page, event);
});

Then('event {name} lists only the tag {name}', async ({page}, _event: string, tag: string) => {
    await expectTags(page, [tag]);
});

Then('event {name} lists the tags {name} and {name}', async ({page}, _event: string, first: string, second: string) => {
    await expectTags(page, [first, second]);
});

Then('event {name} lists no tags', async ({page}, event: string) => {
    await expect(heading(page, event)).toBeVisible();
    await page.waitForLoadState('networkidle');
    await expect(tagsRow(page)).toHaveCount(0);
});

Then('{persona} sees only the tag {name} on the detail of event {name}', async ({page, actAs}, persona: Persona, tag: string, event: string) => {
    await actAs(persona);
    await openEvent(page, event);
    await expectTags(page, [tag]);
});

Then('the tag editing offers only the tags {name} and {name}', async ({page}, first: string, second: string) => {
    const boxes = tagDialog(page).getByRole('checkbox');
    await expect(boxes).toHaveCount(2);
    await expect(tagDialog(page).getByRole('checkbox', {name: first, exact: true})).toBeVisible();
    await expect(tagDialog(page).getByRole('checkbox', {name: second, exact: true})).toBeVisible();
});

Then('{persona} is no longer offered the tag {name} for event {name}', async ({page, actAs}, persona: Persona, tag: string, event: string) => {
    await actAs(persona);
    await openTagEditing(page, event);
    await expect(tagDialog(page).getByRole('checkbox', {name: tag, exact: true})).toHaveCount(0);
});

Given('{persona} holds the permissions {string} but trains no training group', async ({apiAs, userPermissions}, persona: Persona, authorities: string) => {
    const {id} = await memberIdentity(apiAs(personas[persona]));
    await userPermissions.replaceAfterScenarioRestoring(id, authorities.split(',').map((authority) => authority.trim()));
});

Then('the tag editing offers the tags {name} and {name}', async ({page}, first: string, second: string) => {
    await expect(tagDialog(page).getByRole('checkbox', {name: first, exact: true})).toBeVisible();
    await expect(tagDialog(page).getByRole('checkbox', {name: second, exact: true})).toBeVisible();
});

Then('{persona} is not offered to edit the tags of event {name}', async ({page, currentRole}, persona: Persona, event: string) => {
    await expectActing(currentRole, persona);
    await expect(heading(page, event)).toBeVisible();
    await expect(page.getByRole('button', {name: 'Upravit', exact: true}), 'EVENTS:MANAGE is in effect').toBeVisible();
    await expect(page.getByRole('button', {name: 'Upravit štítky'})).toHaveCount(0);
});
