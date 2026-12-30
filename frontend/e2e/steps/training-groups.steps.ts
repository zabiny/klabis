import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {REGISTERED_FIRST_NAME, addTrainee, createTrainingGroup, registerUnplacedMember, trainingGroupPath} from '../support/membersApi';
import {eventually, openFeed} from '../support/notificationsPages';
import {type Persona} from '../support/personas';
import {action, heading, openFromMenu, select, submit} from '../support/ui';

const {Given, When, Then} = createBdd(test);

const TRAINEES = 'ČLENOVÉ';

const traineeRow = (page: Page, lastName: string) => page.getByRole('row').filter({hasText: lastName});

const listedGroup = (page: Page, groupName: string) =>
    page.getByRole('button').filter({has: page.getByRole('cell')}).filter({hasText: groupName});

const openGroupFromMenu = async (page: Page, groupName: string) => {
    await openFromMenu(page, 'Tréninkové skupiny');
    // The row also links the trainers, so the group is opened by its name.
    await listedGroup(page, groupName).getByRole('cell', {name: groupName, exact: true}).click();
    await expect(heading(page, groupName)).toBeVisible();
    await expect(heading(page, TRAINEES)).toBeVisible();
};

Given('training group {name} exists', async ({apiAs, trainingGroups}, name: string) => {
    const admin = apiAs('admin');
    const trainerPath = await registerUnplacedMember(admin, `${name}-trener`);
    trainingGroups[name] = await createTrainingGroup(admin, name, trainerPath);
});

Given('member {name} is a trainee of training group {name}', async ({apiAs, trainingGroups}, lastName: string, groupName: string) => {
    const admin = apiAs('admin');
    await addTrainee(admin, trainingGroupPath(trainingGroups, groupName), await registerUnplacedMember(admin, lastName));
});

Given('member {name} belongs to no training group', async ({apiAs}, lastName: string) => {
    await registerUnplacedMember(apiAs('admin'), lastName);
});

When('{persona} starts adding a trainee to training group {name}', async ({page, actAs}, persona: Persona, groupName: string) => {
    await actAs(persona);
    await openGroupFromMenu(page, groupName);
    await action(page, 'Přidat člena').click();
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
    await expect(page.getByRole('button', {name: 'Přidat člena'})).toBeVisible();
    await expect(traineeRow(page, lastName)).toHaveCount(0);
});

Then('{persona} is notified about member {name} joining the group they train', async ({page, actAs}, persona: Persona, lastName: string) => {
    await actAs(persona);
    await openFeed(page);
    await eventually(page, () => expect(page.getByRole('listitem').first()).toContainText(`Zařazení do tréninkové skupiny: ${REGISTERED_FIRST_NAME} ${lastName}`));
});

Then('member {name} is marked as outside the age range of the group', async ({page}, lastName: string) => {
    await expect(traineeRow(page, lastName).getByText('Mimo věk', {exact: true})).toBeVisible();
});

const offeredTrainee = (page: Page, lastName: string) => page.getByRole('dialog').getByRole('option', {name: lastName});

Then('member {name} is offered as the new trainee', async ({page}, lastName: string) => {
    await expect(offeredTrainee(page, lastName)).toHaveCount(1);
});

Then('member {name} is not offered as the new trainee', async ({page}, lastName: string) => {
    await expect(offeredTrainee(page, lastName)).toHaveCount(0);
});

Then('the training groups page lists training group {name}', async ({page}, groupName: string) => {
    await expect(listedGroup(page, groupName)).toBeVisible();
});

Then('the training groups page does not list training group {name}', async ({page}, groupName: string) => {
    await expect(listedGroup(page, groupName)).toHaveCount(0);
});
