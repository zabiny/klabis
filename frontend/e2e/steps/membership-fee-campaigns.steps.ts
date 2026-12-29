import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test, type ApiClient, type FeeScenarioState} from '../support/fixtures';
import {closeActiveCampaign, nextFreeCampaignYear, publishCampaign, reserveCampaignYear} from '../support/membershipFeesApi';
import {ACTIVE_CAMPAIGN, openFeesPage, PAST_CAMPAIGNS} from '../support/membershipFeesPages';
import type {Persona} from '../support/personas';
import {click, displayedDate, fill, heading, pick, section, submit, confirmDialog} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const startCampaign = async (page: Page, feeState: FeeScenarioState, admin: ApiClient, type: string, deadline: string) => {
    feeState.year ??= await nextFreeCampaignYear(admin);
    await openFeesPage(page);
    await click(page, 'Vypsat kampaň');
    await fill(page, 'Rok', String(feeState.year));
    await fill(page, 'Uzávěrka výběru', deadline);
    await pick(page, 'Typy členského příspěvku', type);
    await submit(page);
};

const campaignYear = (page: Page, sectionName: string, year: number | undefined) =>
    section(page, sectionName).getByText(String(year), {exact: true});

Given('no fee selection campaign is active', async ({apiAs, feeState}) => {
    await reserveCampaignYear(apiAs('admin'), feeState);
});

Given('an active fee selection campaign offers type {name}', async ({apiAs, feeState}, name: string) => {
    await publishCampaign(apiAs('admin'), feeState, [{name}]);
});

Given('an active fee selection campaign offers types {name} and {name}', async ({apiAs, feeState}, first: string, second: string) => {
    await publishCampaign(apiAs('admin'), feeState, [{name: first}, {name: second}]);
});

Given('an active fee selection campaign offers type {name} with yearly fee {int} CZK',
    async ({apiAs, feeState}, name: string, yearlyFee: number) => {
        await publishCampaign(apiAs('admin'), feeState, [{name, yearlyFee}]);
    });

Given('an active fee selection campaign offers type {name} with the voting deadline {day}',
    async ({apiAs, feeState}, name: string, deadline: string) => {
        await publishCampaign(apiAs('admin'), feeState, [{name}], deadline);
    });

Given('a closed fee selection campaign that offered type {name}', async ({apiAs, feeState}, name: string) => {
    const admin = apiAs('admin');
    await publishCampaign(admin, feeState, [{name}]);
    await closeActiveCampaign(admin, feeState);
});

Given('the fee selection campaign is closed', async ({apiAs, feeState}) => {
    await closeActiveCampaign(apiAs('admin'), feeState);
});

When('{persona} starts a fee selection campaign offering type {name} with the voting deadline {day}',
    async ({page, actAs, apiAs, feeState}, persona: Persona, name: string, deadline: string) => {
        await actAs(persona);
        await startCampaign(page, feeState, apiAs('admin'), name, deadline);
    });

When('{persona} opens the membership fees page', async ({page, actAs}, persona: Persona) => {
    await actAs(persona);
    await openFeesPage(page);
});

When('{persona} changes the voting deadline to {day}', async ({page, actAs}, persona: Persona, deadline: string) => {
    await actAs(persona);
    await openFeesPage(page);
    await click(page, 'Změnit uzávěrku');
    await fill(page, 'Uzávěrka výběru', deadline);
    await submit(page);
});

When('{persona} closes the active campaign', async ({page, actAs, feeState}, persona: Persona) => {
    await actAs(persona);
    await openFeesPage(page);
    await click(page, 'Uzavřít kampaň');
    if ((await confirmDialog(page, 'Uzavřít kampaň')).ok()) {
        feeState.closedYear = feeState.year;
    }
});

When('the fee selection campaign ends', async ({apiAs, feeState}) => {
    await closeActiveCampaign(apiAs('admin'), feeState);
});

Then('the membership fees page shows no active campaign', async ({page}) => {
    await openFeesPage(page);
    await expect(page.getByRole('button', {name: 'Vypsat kampaň'})).toBeVisible();
    await expect(heading(page, ACTIVE_CAMPAIGN)).toHaveCount(0);
});

Then('the membership fees page shows the active campaign of the campaign year', async ({page, feeState}) => {
    await openFeesPage(page);
    await expect(campaignYear(page, ACTIVE_CAMPAIGN, feeState.year)).toBeVisible();
});

Then('the membership fees page lists the closed campaign among the past campaigns', async ({page, feeState}) => {
    await openFeesPage(page);
    await expect(campaignYear(page, PAST_CAMPAIGNS, feeState.closedYear).first()).toBeVisible();
});

Then('the active campaign has the voting deadline {day}', async ({page}, deadline: string) => {
    await openFeesPage(page);
    await expect(displayedDate(section(page, ACTIVE_CAMPAIGN), deadline)).toBeVisible();
});
