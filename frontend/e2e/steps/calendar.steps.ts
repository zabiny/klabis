import {expect, type Locator, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {calendarMonthAddress, createManualCalendarItem, findCalendarItemId, MANUAL_ITEM_DATE} from '../support/calendarApi';
import {eventAppPath, EVENT_DATE, REGISTRATION_DEADLINE} from '../support/eventsApi';
import {test, type ApiClient} from '../support/fixtures';
import {embeddedList, memberIdentity} from '../support/halApi';
import {createTrainingGroup, findMemberIdByName, splitName} from '../support/membersApi';
import {scenarioPrefix} from '../support/parameters';
import {expectActing, personas, type Persona} from '../support/personas';
import {attachCalendarItemTags, attachEventTags} from '../support/tagsApi';
import {expectTags, tagDialog} from '../support/tagsPages';
import {action, click, fill, heading, openAddress, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const DEADLINE_PREFIX = 'Přihlášky - ';
const deadlineItemName = (event: string) => `${DEADLINE_PREFIX}${event}`;

const gridItem = (page: Page, name: string): Locator => page.getByText(name, {exact: true}).first().locator('xpath=..');

const tagLine = (item: Locator) => item.getByTestId('calendar-item-tags');

const viewMonthOf = async (page: Page, day: string, itemName: string) => {
    await openAddress(page, calendarMonthAddress(day));
    await expect(gridItem(page, itemName)).toBeVisible();
};

const openCalendarItemDetail = async (page: Page, name: string) => {
    await viewMonthOf(page, MANUAL_ITEM_DATE, name);
    await gridItem(page, name).click();
    await expect(heading(page, name)).toBeVisible();
};

const plainNames = (table: DataTable) => table.raw().map(([name]) => `${scenarioPrefix()}${name}`);

const SECTIONS = {'Můj rozvrh': 'mySchedule', 'Moje skupiny': 'myGroups', 'Ostatní': 'otherItems'} as const;

// Event deadline items are named "Přihlášky - <event>", so the scenario prefix goes after the fixed part.
const itemNames = (table: DataTable) => table.raw().map(([name]) => {
    return name.startsWith(DEADLINE_PREFIX) ? deadlineItemName(`${scenarioPrefix()}${name.slice(DEADLINE_PREFIX.length)}`) : `${scenarioPrefix()}${name}`;
});

const addTrainee = async (admin: ApiClient, name: string, memberId: string, trainedGroups: {deleteAfterScenario: (path: string) => void}) => {
    const trainer = await memberIdentity(admin);
    const group = await createTrainingGroup(admin, name, `/api/members/${trainer.id}`);
    trainedGroups.deleteAfterScenario(group);
    await admin.post(`${group}/members`, {memberId});
};

Given('calendar item {name} exists', async ({apiAs}, name: string) => {
    await createManualCalendarItem(apiAs('admin'), name);
});

Given('calendar item {name} is tagged with {name}', async ({apiAs}, item: string, tag: string) => {
    const admin = apiAs('admin');
    await attachCalendarItemTags(admin, await findCalendarItemId(admin, item, MANUAL_ITEM_DATE), [tag]);
});

Given('these training groups exist:', async ({apiAs}, table: DataTable) => {
    const admin = apiAs('admin');
    const trainer = `/api/members/${(await memberIdentity(admin)).id}`;
    for (const name of plainNames(table)) await createTrainingGroup(admin, name, trainer);
});

Given('event {name} is tagged with the tags:', async ({apiAs}, event: string, table: DataTable) => {
    const admin = apiAs('admin');
    await attachEventTags(admin, (await eventAppPath(admin, event)).split('/').pop()!, plainNames(table));
});

When('{persona} views the calendar month of event {name}', async ({page, actAs}, persona: Persona, event: string) => {
    await actAs(persona);
    await viewMonthOf(page, EVENT_DATE, event);
});

When('{persona} views the calendar month of the registration deadline of event {name}', async ({page, actAs}, persona: Persona, event: string) => {
    await actAs(persona);
    await viewMonthOf(page, REGISTRATION_DEADLINE, deadlineItemName(event));
});

Given('{persona} is a trainee of training group {name}', async ({apiAs, trainedGroups}, persona: Persona, name: string) => {
    await addTrainee(apiAs('admin'), name, (await memberIdentity(apiAs(personas[persona]))).id, trainedGroups);
});

// Example groups get their members by age at bootstrap, so the member may already belong to the group.
Given('member {string} is a trainee of the example training group {string}', async ({apiAs}, fullName: string, groupName: string) => {
    const admin = apiAs('admin');
    const {firstName, lastName} = splitName(fullName);
    const group = embeddedList(await admin.follow(await admin.root(), 'training-groups')).find((candidate) => candidate.name === groupName);
    if (!group) throw new Error(`calendar steps: example training group "${groupName}" not found`);
    const memberId = await findMemberIdByName(admin, firstName, lastName);
    try {
        await admin.post(`/api/training-groups/${group.id}/members`, {memberId});
    } catch (error) {
        if (!/already (in the group|a trainee)/.test(String(error))) throw error;
    }
});

Given('event {name} is tagged with the tag of the example training group {string}', async ({apiAs}, event: string, group: string) => {
    const admin = apiAs('admin');
    await attachEventTags(admin, (await eventAppPath(admin, event)).split('/').pop()!, [group]);
});

Given('calendar item {name} is tagged with the tag of the example training group {string}', async ({apiAs}, item: string, group: string) => {
    const admin = apiAs('admin');
    await attachCalendarItemTags(admin, await findCalendarItemId(admin, item, MANUAL_ITEM_DATE), [group]);
});

When('{persona} views the calendar month of event {name} with only {string} checked', async ({page, actAs}, persona: Persona, event: string, checked: string) => {
    await actAs(persona);
    await viewMonthOf(page, EVENT_DATE, event);
    const wanted = checked.split(', ');
    for (const [label, param] of Object.entries(SECTIONS)) {
        if (wanted.includes(label)) continue;
        await page.getByRole('checkbox', {name: label}).uncheck();
        await expect(page).toHaveURL(new RegExp(`${param}=false`));
    }
    await page.waitForLoadState('networkidle');
});

When('{persona} opens the detail of calendar item {name}', async ({page, actAs}, persona: Persona, name: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, name);
});

When('{persona} opens the detail of the calendar item of event {name}', async ({page, actAs, apiAs}, persona: Persona, event: string) => {
    await actAs(persona);
    const id = await findCalendarItemId(apiAs('admin'), event, EVENT_DATE);
    await openAddress(page, `/calendar-items/${id}`);
    await expect(heading(page, event)).toBeVisible();
});

When('{persona} tags calendar item {name} with {name}', async ({page, actAs}, persona: Persona, item: string, tag: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await click(page, 'Upravit štítky');
    await tagDialog(page).getByRole('checkbox', {name: tag, exact: true}).check();
    await submit(page);
});

When('{persona} renames calendar item {name} to {name}', async ({page, actAs}, persona: Persona, item: string, newName: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await click(page, 'Upravit');
    await fill(page, 'Název', newName);
    await submit(page);
});

When('{persona} deletes calendar item {name}', async ({page, actAs}, persona: Persona, item: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await click(page, 'Smazat');
    await submit(page);
});

Then('the item of event {name} shows the tags {name} and {name}', async ({page}, event: string, first: string, second: string) => {
    await expect(tagLine(gridItem(page, event))).toHaveText(`${first}, ${second}`);
});

Then('the registration deadline of event {name} shows the tag {name}', async ({page}, event: string, tag: string) => {
    await expect(tagLine(gridItem(page, deadlineItemName(event)))).toHaveText(tag);
});

Then('the calendar shows event {name} and its registration deadline with the tags {name} and {name}', async ({page}, event: string, first: string, second: string) => {
    for (const [day, name] of [[EVENT_DATE, event], [REGISTRATION_DEADLINE, deadlineItemName(event)]]) {
        await viewMonthOf(page, day, name);
        await expect(tagLine(gridItem(page, name))).toHaveText(`${first}, ${second}`);
    }
});

Then('the calendar shows the item {name} with the tag {name}', async ({page}, item: string, tag: string) => {
    await viewMonthOf(page, MANUAL_ITEM_DATE, item);
    await expect(tagLine(gridItem(page, item))).toHaveText(tag);
});

Then('the item of event {name} shows all these tags wrapped onto several lines:', async ({page}, event: string, table: DataTable) => {
    const item = gridItem(page, event);
    const line = tagLine(item);
    await expect(line).toHaveText(plainNames(table).join(', '));
    const [nameBox, lineBox] = [await item.getByText(event, {exact: true}).boundingBox(), await line.boundingBox()];
    expect(lineBox!.height, 'the tag line wraps onto more lines than the name').toBeGreaterThan(nameBox!.height * 2);
    expect(await line.evaluate((element) => element.scrollWidth <= element.clientWidth), 'the tag line is not cut').toBe(true);
});

Then('the event {name} and the calendar item {name} show only their names', async ({page}, event: string, item: string) => {
    await expect(gridItem(page, event)).toBeVisible();
    await expect(gridItem(page, item)).toBeVisible();
    await expect(tagLine(gridItem(page, event))).toHaveCount(0);
    await expect(tagLine(gridItem(page, item))).toHaveCount(0);
});

Then('the detail of calendar item {name} lists the tag {name}', async ({page}, item: string, tag: string) => {
    await expect(heading(page, item)).toBeVisible();
    await expectTags(page, [tag]);
});

Then('{persona} sees only the tag {name} on the detail of calendar item {name}', async ({page, actAs}, persona: Persona, tag: string, item: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await expectTags(page, [tag]);
});

Then('the detail of the calendar item of event {name} lists the tag {name}', async ({page}, event: string, tag: string) => {
    await expect(heading(page, event)).toBeVisible();
    await expectTags(page, [tag]);
});

Then('{persona} is offered to change and delete the calendar item {name}', async ({page, currentRole}, persona: Persona, item: string) => {
    await expectActing(currentRole, persona);
    await expect(heading(page, item)).toBeVisible();
    await expect(action(page, 'Upravit')).toBeVisible();
    await expect(action(page, 'Smazat')).toBeVisible();
});

Then('{persona} is not offered to edit the tags of the calendar item {name}', async ({page, currentRole}, persona: Persona, item: string) => {
    await expectActing(currentRole, persona);
    await expect(heading(page, item)).toBeVisible();
    await page.waitForLoadState('networkidle');
    await expect(page.getByRole('button', {name: 'Upravit štítky'})).toHaveCount(0);
});

Then('the calendar shows the item {name} but no longer {name}', async ({page}, kept: string, removed: string) => {
    await viewMonthOf(page, MANUAL_ITEM_DATE, kept);
    await expect(gridItem(page, removed)).toHaveCount(0);
});

Then('the calendar item {name} is shown', async ({page}, item: string) => {
    await expect(heading(page, item)).toBeVisible();
});

// Registration deadlines may fall into another month than the events; the checked sections stay in the address.
const showDayOfItem = async (page: Page, name: string) => {
    const day = name.startsWith(DEADLINE_PREFIX) ? REGISTRATION_DEADLINE : EVENT_DATE;
    const month = new URL(calendarMonthAddress(day), 'http://placeholder').searchParams;
    const [startDate, endDate] = [month.get('startDate')!, month.get('endDate')!];
    const current = new URL(page.url());
    if (current.searchParams.get('startDate') === startDate) return;
    current.searchParams.set('startDate', startDate);
    current.searchParams.set('endDate', endDate);
    await openAddress(page, current.pathname + current.search);
    await page.waitForLoadState('networkidle');
};

Then('the calendar shows the items:', async ({page}, table: DataTable) => {
    for (const name of itemNames(table)) {
        await showDayOfItem(page, name);
        await expect(gridItem(page, name)).toBeVisible();
    }
});

Then('the calendar does not show the items:', async ({page}, table: DataTable) => {
    for (const name of itemNames(table)) {
        await showDayOfItem(page, name);
        await expect(page.getByText(name, {exact: true})).toHaveCount(0);
    }
});
