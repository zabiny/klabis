import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {expectActing, type Persona} from '../support/personas';
import {openFromMenu, submitWith, action} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const channelLabels = {push: 'Push', email: 'E-mail'} as const;
type Channel = keyof typeof channelLabels;

const channelSwitch = (page: Page, type: string, channel: Channel) =>
    page.getByRole('region', {name: 'Kdy chcete být upozorněni'}).getByRole('switch', {name: `${type}: ${channelLabels[channel]}`, exact: true});

const openSettings = async (page: Page, persona: Persona, actAs: (persona: Persona) => Promise<void>) => {
    await actAs(persona);
    await openFromMenu(page, 'Nastavení');
    await expect(page.getByRole('switch').first()).toBeVisible();
};

const saveWhenChanged = async (page: Page) => {
    const save = action(page, 'Uložit změny').first();
    if (await save.isEnabled()) {
        await submitWith(page, save);
    }
};

// The set-up goes through the settings screen: the API client has no PUT and the preferences are the member's own.
const setChannel = async (page: Page, type: string, channel: Channel, on: boolean) => {
    await channelSwitch(page, type, channel).setChecked(on);
    await saveWhenChanged(page);
};

Given('e-mail is switched on for the notification type {string} of {persona}', async ({page, actAs}, type: string, persona: Persona) => {
    await openSettings(page, persona, actAs);
    await setChannel(page, type, 'email', true);
});

Given('push is switched off for the notification type {string} of {persona}', async ({page, actAs}, type: string, persona: Persona) => {
    await openSettings(page, persona, actAs);
    await setChannel(page, type, 'push', false);
});

When('{persona} switches off e-mail for the notification type {string} and saves', async ({page}, _persona: Persona, type: string) => {
    await setChannel(page, type, 'email', false);
});

When('{persona} opens the notification settings', async ({page, actAs}, persona: Persona) => {
    await openSettings(page, persona, actAs);
});

Then('e-mail is shown switched off for the notification type {string} after {persona} reloads the page', async ({page, currentRole}, type: string, persona: Persona) => {
    expectActing(currentRole, persona);
    await page.reload();
    await expect(channelSwitch(page, type, 'email')).not.toBeChecked();
});

Then('push is shown switched off for the notification type {string}', async ({page}, type: string) => {
    await expect(channelSwitch(page, type, 'push')).not.toBeChecked();
});
