import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import type {Persona} from '../support/personas';
import {action, openFromMenu, submitWith} from '../support/ui';

const {Given, When, Then} = createBdd(test);

// Only the start of a run is printed with seconds; the next planned run is not.
const RUN_START = /\d{1,2}\. \d{1,2}\. \d{4} \d{1,2}:\d{2}:\d{2}/;

const jobRow = (page: Page, job: string) =>
    page.getByRole('row').filter({has: page.getByText(job, {exact: true})});

const runStart = async (page: Page, job: string) => (await jobRow(page, job).innerText()).match(RUN_START)?.[0];

Given('{persona} has opened application management', async ({actAs, page}, persona: Persona) => {
    await actAs(persona);
    await openFromMenu(page, 'Správa aplikace');
    await expect(page.getByRole('tab', {name: 'Naplánované úlohy', exact: true})).toHaveAttribute('aria-selected', 'true');
});

When('{persona} runs the job {string}', async ({page, previousRunStarts}, _persona: Persona, job: string) => {
    const row = jobRow(page, job);
    await expect(row).toBeVisible();
    previousRunStarts[job] = await runStart(page, job);
    const response = await submitWith(page, action(row, 'Spustit nyní'));
    expect(response.status()).toBe(204);
});

Then('the job {string} shows a new successful run', async ({page, previousRunStarts}, job: string) => {
    const row = jobRow(page, job);
    // The previous run stays shown until the new one finishes, so its start has to change.
    await expect.poll(async () => {
        const start = await runStart(page, job);
        return start !== undefined && start !== previousRunStarts[job];
    }).toBe(true);
    await expect(row.getByText('Úspěch', {exact: true})).toBeVisible();
});
