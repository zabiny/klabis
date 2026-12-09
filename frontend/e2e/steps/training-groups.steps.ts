import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import type {Linked} from '../support/halApi';
import {REGISTERED_FIRST_NAME, addTrainee, createTrainingGroup, registerUnplacedMember, registerUnplacedMemberBornIn, trainingGroupPath} from '../support/membersApi';
import {eventually, openFeed} from '../support/notificationsPages';
import {expectActing, type Persona} from '../support/personas';
import {action, heading, openAddress, openFromMenu, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const TRAINEES = 'ČLENOVÉ';
const birthYears = new Map<string, number>();

const appPath = (apiPath: string) => apiPath.replace(/^\/api/, '');

const traineeRow = (page: Page, lastName: string) => page.getByRole('row').filter({hasText: lastName});

const listedGroup = (page: Page, groupName: string) =>
    page.getByRole('button', {name: /^Row \d+$/}).filter({hasText: groupName});

const openGroupFromMenu = async (page: Page, groupName: string) => {
    await openFromMenu(page, 'Tréninkové skupiny');
    await listedGroup(page, groupName).click();
    await expect(heading(page, groupName)).toBeVisible();
    await expect(heading(page, TRAINEES)).toBeVisible();
};

Given('training group {name} exists', async ({apiAs}, name: string) => {
    const admin = apiAs('admin');
    const trainerPath = await registerUnplacedMember(admin, `${name}-trener`);
    await createTrainingGroup(admin, name, trainerPath);
});

Given('member {name} is a trainee of training group {name}', async ({apiAs}, lastName: string, groupName: string) => {
    const admin = apiAs('admin');
    const {path, birthYear} = await registerUnplacedMemberBornIn(admin, lastName);
    birthYears.set(lastName, birthYear);
    await addTrainee(admin, trainingGroupPath(groupName), path);
});

When('{persona} moves member {name} from training group {name} to training group {name}', async ({page, actAs}, persona: Persona, lastName: string, from: string, to: string) => {
    await actAs(persona);
    await openGroupFromMenu(page, from);
    await action(traineeRow(page, lastName), 'Přeřadit do jiné skupiny').click();
    await select(page, 'Cílová skupina', to);
    await submit(page);
});

When('{persona} opens the training groups page', async ({page, actAs}, persona: Persona) => {
    await actAs(persona);
    await openFromMenu(page, 'Tréninkové skupiny');
});

When('{persona} opens the detail of training group {name}', async ({page, actAs}, persona: Persona, groupName: string) => {
    await actAs(persona);
    await openAddress(page, appPath(trainingGroupPath(groupName)));
});

When('{persona} opens the detail of training group {name} from the main menu', async ({page, actAs}, persona: Persona, groupName: string) => {
    await actAs(persona);
    await openGroupFromMenu(page, groupName);
});

Then('training group {name} now has member {name} among its trainees', async ({page, actAs}, groupName: string, lastName: string) => {
    await actAs('Jan');
    await openGroupFromMenu(page, groupName);
    await expect(traineeRow(page, lastName)).toBeVisible();
});

Then('training group {name} no longer has member {name} among its trainees', async ({page, actAs}, groupName: string, lastName: string) => {
    await actAs('Jan');
    await openGroupFromMenu(page, groupName);
    await expect(page.getByText('Skupina nemá žádné členy.')).toBeVisible();
    await expect(traineeRow(page, lastName)).toHaveCount(0);
});

Then('{persona} is notified that member {name} moved from training group {name} to training group {name}', async ({page, actAs}, persona: Persona, lastName: string, from: string, to: string) => {
    const member = `${REGISTERED_FIRST_NAME} ${lastName}`;
    await actAs(persona);
    await openFeed(page);
    await eventually(page, async () => {
        const newest = page.getByRole('listitem').first();
        await expect(newest).toContainText(`Zařazení do tréninkové skupiny: ${member}`);
        await expect(newest).toContainText(`${member} přechází z tréninkové skupiny ${from} do skupiny ${to}.`);
    });
});

Then('{persona} is denied access to the training group detail', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await expect(heading(page, 'Přístup odepřen')).toBeVisible();
    await expect(action(page, 'Přeřadit do jiné skupiny')).toHaveCount(0);
});

Then('member {name} is marked as outside the age range of training group {name}', async ({page, apiAs}, lastName: string, groupName: string) => {
    const {ageRange} = await apiAs('admin').get(trainingGroupPath(groupName)) as Linked;
    const age = new Date().getFullYear() - birthYears.get(lastName)!;
    const badge = traineeRow(page, lastName).getByText('Mimo věk', {exact: true});
    await expect(badge).toBeVisible();
    await badge.hover();
    await expect(page.getByRole('tooltip')).toHaveText(`${age} let, skupina ${ageRange.minAge}–${ageRange.maxAge}`);
});

Then('the training groups page lists training group {name}', async ({page}, groupName: string) => {
    await expect(listedGroup(page, groupName)).toBeVisible();
});

Then('the training groups page lists only the groups {persona} trains', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await expect(page.getByRole('button', {name: /^Row \d+$/})).toHaveCount(1);
});

Then('{persona} is not offered to create a training group', async ({page, currentRole}, persona: Persona) => {
    expectActing(currentRole, persona);
    await expect(heading(page, 'Tréninkové skupiny').first()).toBeVisible();
    await expect(action(page, 'Vytvořit tréninkovou skupinu')).toHaveCount(0);
});

