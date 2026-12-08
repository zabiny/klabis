import {expect, type Page} from '@playwright/test';
import {createBdd} from 'playwright-bdd';
import {openEvent} from '../support/eventsPages';
import {test} from '../support/fixtures';
import {type Persona} from '../support/personas';
import {expectTags, tagDialog} from '../support/tagsPages';
import {click, submit} from '../support/ui';

const {When, Then} = createBdd(test);

const openTagEditing = async (page: Page, name: string) => {
    await openEvent(page, name);
    await click(page, 'Upravit štítky');
    await expect(tagDialog(page).getByRole('checkbox').first()).toBeVisible();
};

When('{persona} tags event {name} with {name}', async ({page, actAs}, persona: Persona, event: string, tag: string) => {
    await actAs(persona);
    await openTagEditing(page, event);
    await tagDialog(page).getByRole('checkbox', {name: tag, exact: true}).check();
    await submit(page, 'Odeslat');
});

Then('{persona} sees only the tag {name} on the detail of event {name}', async ({page, actAs}, persona: Persona, tag: string, event: string) => {
    await actAs(persona);
    await openEvent(page, event);
    await expectTags(page, [tag]);
});
