import {expect} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {test} from '../support/fixtures';
import {memberIdentity} from '../support/halApi';
import {createTrainingGroup} from '../support/membersApi';
import {personas, type Persona} from '../support/personas';
import {heading} from '../support/ui';

const {Given, Then} = createBdd(test);

Given('{persona} trains training group {name}', async ({apiAs, trainedGroups, trainingGroups}, persona: Persona, name: string) => {
    const admin = apiAs('admin');
    const trainer = await memberIdentity(apiAs(personas[persona]));
    const path = await createTrainingGroup(admin, name, `/api/members/${trainer.id}`);
    trainingGroups[name] = path;
    trainedGroups.deleteAfterScenario(path);
});

Then('the tag list is shown', async ({page}) => {
    await expect(heading(page, 'Štítky')).toBeVisible();
});
