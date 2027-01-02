import type {APIRequestContext, APIResponse, BrowserContext, Page} from '@playwright/test';
import {test as base} from 'playwright-bdd';
import {waitForApp} from './app';
import {findMemberHrefByName, splitName} from './membersApi';
import {withdrawChoice} from './membershipFeesApi';
import {personas, type Persona} from './personas';
import {readSession, type Role, type RoleSession} from './roles';
import {renewSession} from './session';

export type HalResource = {
    _links?: Record<string, {href: string}>;
    _templates?: Record<string, {target?: string}>;
};

export type ApiClient = {
    root: () => Promise<HalResource>;
    get: (path: string) => Promise<HalResource>;
    post: (path: string, body: unknown) => Promise<HalResource>;
    put: (path: string, body: unknown) => Promise<HalResource>;
    // Edits of members and events are refused without the ETag of the current data, so it is loaded first.
    patch: (path: string, body: unknown) => Promise<HalResource>;
    // Returns the path of the created resource from the Location header.
    create: (path: string, body: unknown) => Promise<string>;
    delete: (path: string) => Promise<HalResource>;
    follow: (resource: HalResource, rel: string) => Promise<HalResource>;
    templateTarget: (resource: HalResource, template: string) => string;
};

export type GuardianScenarioState = Record<string, { minor: string }>;

export type TrainingGroupPaths = Record<string, string>;

export type FreeGroupPaths = Record<string, string>;

export type FeeScenarioState = { year?: number; closedYear?: number; campaignPath?: string };

// Start of the last run of a job (as displayed) before the scenario ran it.
export type PreviousRunStarts = Record<string, string | undefined>;

export type MinorChoices = {
    // The seeded minors are shared by all scenarios, so a choice made on their behalf is withdrawn again after the scenario.
    withdrawAfterScenario: (guardian: Persona, minorFullName: string) => void;
};

// What the edit form of a registration offered when it was opened again.
export type ReopenedRegistrationForm = {category?: string; siCardNumber?: string};

export type TrainedGroups = {
    // A trainer cannot be suspended while he trains a group alone, so groups of the shared seeded members are deleted again.
    deleteAfterScenario: (groupPath: string) => void;
};

type Fixtures = {
    trainedGroups: TrainedGroups;
    reopenedForm: ReopenedRegistrationForm;
    trainingGroups: TrainingGroupPaths;
    freeGroups: FreeGroupPaths;
    previousRunStarts: PreviousRunStarts;
    minorChoices: MinorChoices;
    feeState: FeeScenarioState;
    guardians: GuardianScenarioState;
    actAs: (persona: Persona) => Promise<void>;
    // A page signed in as the persona in a browser of its own, so the main page keeps whatever it has open.
    openSecondBrowser: (persona: Persona) => Promise<Page>;
    currentRole: { value?: Role };
};

type WorkerFixtures = {
    sessionOf: (role: Role) => Promise<RoleSession>;
    apiAs: (role: Role) => ApiClient;
};

const oidcUser = (session: RoleSession) => JSON.parse(session.oidc[0][1]) as {access_token: string; expires_at: number};

// Mirrors parseHalHref/serializeHalHref in src/api/hateoas.ts (not importable: generated types / window).
// HAL hrefs carry the backend origin; only path and query are kept so calls go through E2E_BASE_URL.
const toPath = (href: string) => {
    const url = new URL(href, 'http://placeholder');
    return url.pathname + url.search;
};

// The OIDC user lives in sessionStorage of the app origin, so it is written from a blank page served on that origin.
const SESSION_PAGE = '/e2e-session';

const signIn = async (page: Page, session: RoleSession) => {
    await page.context().clearCookies();
    await page.context().addCookies(session.cookies);
    await page.route(SESSION_PAGE, (route) => route.fulfill({contentType: 'text/html', body: '<!doctype html>'}), {times: 1});
    await page.goto(SESSION_PAGE);
    await page.evaluate((entries) => {
        sessionStorage.clear();
        for (const [key, value] of entries) sessionStorage.setItem(key, value);
    }, session.oidc);
    await page.goto('/');
    await waitForApp(page);
};

export const test = base.extend<Fixtures, WorkerFixtures>({
    // eslint-disable-next-line no-empty-pattern
    currentRole: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    reopenedForm: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    guardians: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    trainingGroups: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    freeGroups: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    previousRunStarts: async ({}, provide) => {
        await provide({});
    },
    // eslint-disable-next-line no-empty-pattern
    feeState: async ({}, provide) => {
        await provide({});
    },
    // withdrawChoice does nothing when the summary offers no removal (no choice or no active campaign).
    minorChoices: async ({apiAs}, provide) => {
        const pending: {guardian: Persona; minorFullName: string}[] = [];
        await provide({withdrawAfterScenario: (guardian, minorFullName) => void pending.push({guardian, minorFullName})});
        const errors: unknown[] = [];
        for (const {guardian, minorFullName} of pending) {
            try {
                const {firstName, lastName} = splitName(minorFullName);
                await withdrawChoice(apiAs(personas[guardian]), await findMemberHrefByName(apiAs('admin'), firstName, lastName));
            } catch (error) {
                errors.push(error);
            }
        }
        if (errors.length) throw new AggregateError(errors, 'minorChoices: withdrawing choices made for minors failed');
    },
    trainedGroups: async ({apiAs}, provide) => {
        const paths: string[] = [];
        await provide({deleteAfterScenario: (groupPath) => void paths.push(groupPath)});
        const admin = apiAs('admin');
        for (const path of paths) {
            await admin.delete(admin.templateTarget(await admin.get(path), 'deleteTrainingGroup'));
        }
    },
    sessionOf: [async ({browser}, provide, workerInfo) => {
        // Calls are chained per role, so concurrent callers near expiry share one renewal.
        const sessions = new Map<Role, Promise<RoleSession>>();
        await provide((role) => {
            const next = (sessions.get(role) ?? Promise.resolve(readSession(role))).then((session) =>
                oidcUser(session).expires_at * 1000 - Date.now() < 60_000
                    ? renewSession(browser, workerInfo.project.use.baseURL, role)
                    : session);
            sessions.set(role, next);
            return next;
        });
    }, {scope: 'worker'}],
    // Worker-scoped so the API root and the request context are reused across scenarios; scenario data is never cached here.
    apiAs: [async ({playwright, sessionOf}, provide, workerInfo) => {
        const {baseURL} = workerInfo.project.use;
        const contexts = new Map<Role, {token: string; context: APIRequestContext}>();
        const clients = new Map<Role, ApiClient>();

        const clientFor = (role: Role): ApiClient => {
            const existing = clients.get(role);
            if (existing) return existing;

            const getContext = async () => {
                const token = oidcUser(await sessionOf(role)).access_token;
                const cached = contexts.get(role);
                if (cached?.token === token) return cached.context;
                await cached?.context.dispose();
                const context = await playwright.request.newContext({
                    baseURL,
                    ignoreHTTPSErrors: true,
                    extraHTTPHeaders: {
                        Authorization: `Bearer ${token}`,
                        Accept: 'application/prs.hal-forms+json',
                    },
                });
                contexts.set(role, {token, context});
                return context;
            };

            const send = async (method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE', path: string, body?: unknown, headers?: Record<string, string>): Promise<APIResponse> => {
                const response = await (await getContext()).fetch(toPath(path), {method, data: body, headers});
                if (!response.ok()) {
                    throw new Error(`API ${method} ${path} failed with ${response.status()}: ${await response.text()}`);
                }
                return response;
            };

            const call = async (method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE', path: string, body?: unknown, headers?: Record<string, string>) => {
                const text = await (await send(method, path, body, headers)).text();
                return text ? JSON.parse(text) : {};
            };

            const currentStateCondition = async (path: string): Promise<Record<string, string>> => {
                const etag = (await send('GET', path)).headers().etag;
                if (!etag) throw new Error(`api fixture: GET ${path} returned no ETag header`);
                return {'If-Match': etag};
            };

            let apiRoot: HalResource | undefined;

            const client: ApiClient = {
                root: async () => (apiRoot ??= await call('GET', '/api')),
                get: (path) => call('GET', path),
                post: (path, body) => call('POST', path, body),
                put: (path, body) => call('PUT', path, body),
                patch: async (path, body) => call('PATCH', path, body, await currentStateCondition(path)),
                create: async (path, body) => {
                    const location = (await send('POST', path, body)).headers().location;
                    if (!location) throw new Error(`api fixture: POST ${path} returned no Location header`);
                    return toPath(location);
                },
                delete: (path) => call('DELETE', path),
                follow: (resource, rel) => {
                    const href = resource._links?.[rel]?.href;
                    if (!href) throw new Error(`api fixture: link "${rel}" missing, available: ${Object.keys(resource._links ?? {})}`);
                    return call('GET', href.replace(/\{[^}]*\}/g, ''));
                },
                templateTarget: (resource, template) => {
                    // Spring HATEOAS omits the target when it equals self.
                    const target = resource._templates?.[template]?.target ?? resource._links?.self?.href;
                    if (!target) throw new Error(`api fixture: template "${template}" missing, available: ${Object.keys(resource._templates ?? {})}`);
                    return target;
                },
            };
            clients.set(role, client);
            return client;
        };

        await provide(clientFor);
        await Promise.all([...contexts.values()].map(({context}) => context.dispose()));
    }, {scope: 'worker'}],
    // Switches the browser to the persona's session only when another role is signed in, so consecutive steps of
    // one persona continue on the current page. Restoring the OIDC user directly skips the sign-in redirect.
    actAs: async ({page, currentRole, sessionOf}, provide) => {
        await provide(async (persona) => {
            const role = personas[persona];
            if (currentRole.value === role) return;
            await signIn(page, await sessionOf(role));
            currentRole.value = role;
        });
    },
    openSecondBrowser: async ({browser, baseURL, sessionOf}, provide) => {
        const contexts: BrowserContext[] = [];
        await provide(async (persona) => {
            const context = await browser.newContext({baseURL, ignoreHTTPSErrors: true});
            contexts.push(context);
            const page = await context.newPage();
            await signIn(page, await sessionOf(personas[persona]));
            return page;
        });
        await Promise.all(contexts.map((context) => context.close()));
    },
});
