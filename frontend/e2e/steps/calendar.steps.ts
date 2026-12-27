import {expect, type Locator, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {calendarMonthAddress, createManualCalendarItem, MANUAL_ITEM_DATE} from '../support/calendarApi';
import {eventAppPath, EVENT_DATE} from '../support/eventsApi';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {createTrainingGroup} from '../support/membersApi';
import {scenarioPrefix} from '../support/parameters';
import {expectActing, type Persona} from '../support/personas';
import {attachEventTags} from '../support/tagsApi';
import {expectTags, tagDialog} from '../support/tagsPages';
import {click, heading, openAddress, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const gridItem = (page: Page, name: string): Locator => page.getByText(name, {exact: true}).first().locator('xpath=..');

// The heading is capitalised by CSS only, so the accessible name may keep the lower case.
const monthHeading = (isoDate: string) => {
    const [year, month] = isoDate.split('-').map(Number);
    return new RegExp(`^${new Intl.DateTimeFormat('cs-CZ', {month: 'long', year: 'numeric'}).format(new Date(year, month - 1))}$`, 'i');
};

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

Given('calendar item {name} exists', async ({apiAs}, name: string) => {
    await createManualCalendarItem(apiAs('admin'), name);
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

When('{persona} tags calendar item {name} with {name}', async ({page, actAs}, persona: Persona, item: string, tag: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await click(page, 'Upravit štítky');
    await tagDialog(page).getByRole('checkbox', {name: tag, exact: true}).check();
    await submit(page);
});

Given('{persona} has opened event {name} from its month in the calendar', async ({page, actAs}, persona: Persona, event: string) => {
    await actAs(persona);
    await viewMonthOf(page, EVENT_DATE, event);
    await gridItem(page, event).click();
    await expect(heading(page, event)).toBeVisible();
});

Then('{persona} sees the month of event {name} in the calendar', async ({page, currentRole}, persona: Persona, event: string) => {
    expectActing(currentRole, persona);
    await expect(heading(page, monthHeading(EVENT_DATE))).toBeVisible();
    await expect(gridItem(page, event)).toBeVisible();
});

Then('the item of event {name} shows all these tags wrapped onto several lines:', async ({page}, event: string, table: DataTable) => {
    const item = gridItem(page, event);
    const line = tagLine(item);
    await expect(line).toHaveText(plainNames(table).join(', '));
    const [nameBox, lineBox] = [await item.getByText(event, {exact: true}).boundingBox(), await line.boundingBox()];
    expect(lineBox!.height, 'the tag line wraps onto more lines than the name').toBeGreaterThan(nameBox!.height * 2);
    expect(await line.evaluate((element) => element.scrollWidth <= element.clientWidth), 'the tag line is not cut').toBe(true);
});

Then('{persona} sees only the tag {name} on the detail of calendar item {name}', async ({page, actAs}, persona: Persona, tag: string, item: string) => {
    await actAs(persona);
    await openCalendarItemDetail(page, item);
    await expectTags(page, [tag]);
});
