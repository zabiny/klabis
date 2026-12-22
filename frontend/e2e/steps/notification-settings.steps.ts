import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {expectActing, type Persona} from '../support/personas';
import {openFromMenu, submitWith, action} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const channelLabels = {push: 'Push', email: 'E-mail'} as const;
type Channel = keyof typeof channelLabels;

const channelSwitch = (page: Page, category: string, channel: Channel) =>
    page.getByRole('region', {name: 'Kdy chcete být upozorněni'}).getByRole('switch', {name: `${category}: ${channelLabels[channel]}`, exact: true});

const openSettings = async (page: Page, persona: Persona, actAs: (persona: Persona) => Promise<void>) => {
    await actAs(persona);
    await openFromMenu(page, 'Nastavení');
    await expect(page.getByRole('switch').first()).toBeVisible();
};

// The saved state is awaited through the confirmation, so a following step does not edit while the page still refreshes.
const setChannel = async (page: Page, category: string, channel: Channel, on: boolean) => {
    const toggle = channelSwitch(page, category, channel);
    if ((await toggle.isChecked()) === on) return;
    await toggle.setChecked(on);
    await submitWith(page, action(page, 'Uložit změny').first());
    await expect(page.getByText('Nastavení notifikací bylo uloženo.')).toBeVisible();
    await expect(toggle).toBeChecked({checked: on});
};

Given('e-mail is switched on for the notification category {string} of {persona}', async ({page, actAs}, category: string, persona: Persona) => {
    await openSettings(page, persona, actAs);
    await setChannel(page, category, 'email', true);
});

Given('push is switched off for the notification category {string} of {persona}', async ({page, actAs}, category: string, persona: Persona) => {
    await openSettings(page, persona, actAs);
    await setChannel(page, category, 'push', false);
});

When('{persona} switches off e-mail for the notification category {string} and saves', async ({page}, _persona: Persona, category: string) => {
    await setChannel(page, category, 'email', false);
});

When('{persona} opens the notification settings', async ({page, actAs}, persona: Persona) => {
    await openSettings(page, persona, actAs);
});

Then('e-mail is shown switched off for the notification category {string} after {persona} reloads the page', async ({page, currentRole}, category: string, persona: Persona) => {
    expectActing(currentRole, persona);
    await page.reload();
    await expect(channelSwitch(page, category, 'email')).not.toBeChecked();
});

Then('push is shown switched off for the notification category {string}', async ({page}, category: string) => {
    await expect(channelSwitch(page, category, 'push')).not.toBeChecked();
});
