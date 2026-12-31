import {expect, type Page} from '@playwright/test';
import {createBdd, type DataTable} from 'playwright-bdd';
import {test} from '../support/fixtures';
import type {Persona} from '../support/personas';
import {scenarioPrefix} from '../support/parameters';
import {action, fill, openAddress, openFromMenu, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const TAB_ADDRESSES: Record<string, string> = {
    'Disciplíny': 'disciplines',
    'Typy akcí': 'event-types',
    'Šablony kategorií': 'category-presets',
};

const tab = (page: Page, name: string) =>
    page.getByRole('navigation', {name: 'Nastavení akcí'}).getByRole('link', {name, exact: true});

const openTab = async (page: Page, name: string) => {
    await openAddress(page, `/event-settings/${TAB_ADDRESSES[name]}`);
    await expect(tab(page, name)).toHaveAttribute('aria-current', 'page');
};

Given('{persona} has opened the tab {string} of event settings', async ({actAs, page}, persona: Persona, name: string) => {
    await actAs(persona);
    await openTab(page, name);
});

When('{persona} opens {string} from the main menu', async ({actAs, page}, persona: Persona, item: string) => {
    await actAs(persona);
    await openFromMenu(page, item);
});

When('{persona} creates event type {string} on the tab', async ({page}, _persona: Persona, name: string) => {
    await action(page, 'Přidat typ akce').first().click();
    await fill(page, 'Název', `${scenarioPrefix()}${name}`);
    await submit(page);
});

Then('the event settings page shows the tabs:', async ({page}, tabs: DataTable) => {
    for (const [name] of tabs.raw()) {
        await expect(tab(page, name)).toBeVisible();
    }
});

Then('the tab {string} is selected', async ({page}, name: string) => {
    const selectedInPage = page.getByRole('tab', {name, exact: true, selected: true});
    const selectedByAddress = tab(page, name).and(page.locator('[aria-current="page"]'));
    await expect(selectedInPage.or(selectedByAddress)).toBeVisible();
});

Then('the tab {string} lists event type {string}', async ({page}, name: string, eventType: string) => {
    await expect(tab(page, name)).toHaveAttribute('aria-current', 'page');
    await expect(page.getByRole('cell', {name: `${scenarioPrefix()}${eventType}`})).toBeVisible();
});
