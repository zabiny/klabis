import {expect, type Locator, type Page} from '@playwright/test';
import {waitForApp} from './app';
import {toDisplayDate} from './dates';

const escapeRegExp = (text: string) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

// Required fields append a "*" marker to their accessible name.
const field = (page: Page, label: string) => page.getByLabel(new RegExp(`^${escapeRegExp(label)} ?\\*?$`));

export const action = (scope: Page | Locator, label: string) =>
    scope.getByRole('button', {name: label, exact: true})
        .or(scope.getByRole('link', {name: label, exact: true}));

export const click = (page: Page, label: string) => action(page, label).first().click();

export const fill = (page: Page, label: string, value: string) => field(page, label).fill(value);

export const select = (page: Page, label: string, option: string) => field(page, label).selectOption({label: option});

// A single choice offered as a row of buttons instead of a drop-down.
export const choose = (page: Page, label: string, option: string) =>
    page.getByRole('group', {name: label, exact: true}).getByRole('button', {name: option, exact: true}).click();

const PRESET_COUNTRIES: Record<string, string> = {
    CZ: 'Česko', SK: 'Slovensko', AT: 'Rakousko', PL: 'Polsko', DE: 'Německo', SE: 'Švédsko', NO: 'Norsko', DK: 'Dánsko',
};

// Country picker: preset countries are chosen from the select, any other code through "Jiný stát…" and the code input.
export const chooseCountry = async (page: Page, label: string, code: string) => {
    const preset = PRESET_COUNTRIES[code];
    await select(page, label, preset ?? 'Jiný stát…');
    if (!preset) {
        await page.getByRole('textbox', {name: `Kód státu (${label})`}).fill(code);
    }
};

export const pick = async (page: Page, label: string, option: string) => {
    await field(page, label).fill(option);
    await page.getByRole('option', {name: option, exact: true}).click();
    await expect(page.getByRole('button', {name: `Odebrat ${option}`})).toBeVisible();
};

// Waits for the backend answer to the submitted form, so a following step neither aborts the request by navigating
// away nor checks the outcome too early. A refused form stays open with its error for the Then step to observe.
export const submitWith = async (page: Page, trigger: Locator) => {
    const answered = page.waitForResponse((response) => response.url().includes('/api/') && response.request().method() !== 'GET');
    await trigger.click();
    const response = await answered;
    if (response.ok()) {
        await expect(page.getByRole('dialog')).toHaveCount(0);
    }
    return response;
};

export const submit = (page: Page, label = 'Odeslat') => submitWith(page, action(page, label).first());

// Confirmation dialogs submit with the verb of the action, which the page behind them often offers too.
export const confirmDialog = (page: Page, label: string) => submitWith(page, action(page.getByRole('dialog').last(), label));

export const openAddress = async (page: Page, path: string) => {
    await page.goto(path);
    await waitForApp(page);
};

// The sidebar comes first among the navigation landmarks.
export const menuEntry = (page: Page, item: string) =>
    page.getByRole('navigation').getByRole('link', {name: item, exact: true}).first();

// A refused form stays open in its modal, which would block the menu.
export const openFromMenu = async (page: Page, item: string) => {
    const closeDialog = page.getByRole('dialog').getByRole('button', {name: 'Zavřít dialog', exact: true});
    if (await closeDialog.count()) {
        await closeDialog.click();
    }
    await menuEntry(page, item).click();
};

export const heading = (page: Page, name: string | RegExp) => page.getByRole('heading', {name, exact: true});

// Every section of a page is a region named by its heading.
export const section = (page: Page, name: string) => page.getByRole('region', {name, exact: true});

export const displayedDate = (scope: Page | Locator, iso: string) => scope.getByText(toDisplayDate(iso), {exact: true});

// A CZK amount as the app prints it: whole amounts without decimals, a space as the thousands separator.
export const displayedCzk = (amount: number) =>
    `${String(amount).replace(/\B(?=(\d{3})+(?!\d))/g, ' ')} Kč`;

// Finds a CZK amount inside a longer text. A positive pattern also matches the absolute value of a negative amount,
// which transaction history rows (a charge shows as a negative amount) rely on, but never the tail of a larger one.
export const czechAmount = (amount: number) =>
    new RegExp(amount < 0 ? displayedCzk(amount) : `(?<!\\d ?)${displayedCzk(amount)}`);

// Closes every open modal (warnings stay open over the page they belong to).
export const dismissDialogs = async (page: Page) => {
    const dialog = page.getByRole('dialog');
    for (let open = await dialog.count(); open > 0; open = await dialog.count()) {
        await dialog.last().getByRole('button', {name: /^(Zavřít dialog|Zavřít)$/}).first().click();
        await expect.poll(() => dialog.count()).toBeLessThan(open);
    }
};
