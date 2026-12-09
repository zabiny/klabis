import {expect} from '@playwright/test';
import type {ApiClient} from './fixtures';
import {minorDateOfBirth} from './dates';
import {embeddedList, type Linked} from './halApi';

export const REGISTERED_FIRST_NAME = 'Karel';

let sequence = 0;

// A Czech birth number is valid when the ten digits are divisible by 11; the digits after the date are unique per call.
const birthNumber = (dateOfBirth: string) => {
    const [year, month, day] = dateOfBirth.split('-');
    const datePart = `${year.slice(2)}${month}${day}`;
    const serial = String((Math.floor(Math.random() * 1000) + sequence++) % 1000).padStart(3, '0');
    return `${datePart}/${serial}${Number(`${datePart}${serial}`) % 11 % 10}`;
};

// Registration numbers allow 100 members per birth year and nothing is cleaned up, so adults are spread over
// birth years 1954-2005 (ten-digit birth numbers, always adult).
export const adultDateOfBirth = () => `${1954 + Math.floor(Math.random() * 52)}-05-17`;

// Training groups count age by birth year and the example groups cover every age up to 100, so adults who must stay
// in no training group (move and notification scenarios) are born in 1900-1925, older than every example range.
export const unplacedAdultDateOfBirth = () => `${1900 + Math.floor(Math.random() * 26)}-05-17`;

export const guardianEmail = (lastName: string) =>
    `${lastName.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9-]/g, '')}@example.com`;

export const registrationBody = (lastName: string, dateOfBirth = adultDateOfBirth()) => ({
    firstName: REGISTERED_FIRST_NAME,
    lastName,
    dateOfBirth,
    gender: 'MALE',
    nationality: 'CZ',
    birthNumber: birthNumber(dateOfBirth),
    email: guardianEmail(lastName),
    phone: '+420 777 111 222',
    address: {street: 'Hlavní 1', city: 'Brno', postalCode: '60200', country: 'CZ'},
});

export const registerMember = async (admin: ApiClient, lastName: string, dateOfBirth = adultDateOfBirth()) => {
    const members = await admin.follow(await admin.root(), 'members');
    return admin.create(admin.templateTarget(members, 'registerMember'), registrationBody(lastName, dateOfBirth));
};

// Registration numbers keep only two birth year digits, so a member born in 1914 can collide with one born in 2014;
// a collision is retried with another birth year.
export const registerUnplacedMemberBornIn = async (admin: ApiClient, lastName: string) => {
    for (let attempt = 1; ; attempt++) {
        const dateOfBirth = unplacedAdultDateOfBirth();
        try {
            return {path: await registerMember(admin, lastName, dateOfBirth), birthYear: Number(dateOfBirth.slice(0, 4))};
        } catch (error) {
            if (attempt === 10 || !String(error).includes('registration-number-already-in-use')) throw error;
        }
    }
};

export const registerUnplacedMember = async (admin: ApiClient, lastName: string) =>
    (await registerUnplacedMemberBornIn(admin, lastName)).path;


export const registerMinorWithNewGuardian = async (admin: ApiClient, lastName: string, guardianLastName: string) => {
    const members = await admin.follow(await admin.root(), 'members');
    return admin.create(admin.templateTarget(members, 'registerMember'), {
        ...registrationBody(lastName, minorDateOfBirth()),
        email: undefined,
        phone: undefined,
        legalGuardians: [{firstName: REGISTERED_FIRST_NAME, lastName: guardianLastName, email: guardianEmail(guardianLastName), phone: '+420 777 333 444'}],
    });
};

// A member's user id is the member id, so existing members become guardians by the last segment of their path.
export const registerMinorWithGuardians = async (admin: ApiClient, lastName: string, guardianPaths: string[]) => {
    const members = await admin.follow(await admin.root(), 'members');
    return admin.create(admin.templateTarget(members, 'registerMember'), {
        ...registrationBody(lastName, minorDateOfBirth()),
        email: undefined,
        phone: undefined,
        legalGuardians: guardianPaths.map((path) => ({userId: path.split('/').pop()})),
    });
};

export const memberAccount = async (admin: ApiClient, memberPath: string) =>
    admin.follow(await admin.get(memberPath), 'account') as Promise<Linked>;

export const depositTo = async (admin: ApiClient, memberPath: string, amount: number) => {
    const account = await memberAccount(admin, memberPath);
    await admin.post(admin.templateTarget(account, 'deposit'), {amount});
};

// Deposits or charges the difference; a charge down to a non-negative target never crosses zero, so it notifies nobody.
export const setBalance = async (admin: ApiClient, memberPath: string, target: number) => {
    const account = await memberAccount(admin, memberPath);
    const difference = target - (account.balance as number);
    if (difference > 0) await admin.post(admin.templateTarget(account, 'deposit'), {amount: difference});
    if (difference < 0) await admin.post(admin.templateTarget(account, 'charge'), {amount: -difference});
};

export const chargeTo = async (admin: ApiClient, memberPath: string, amount: number) => {
    const account = await memberAccount(admin, memberPath);
    await admin.post(admin.templateTarget(account, 'charge'), {amount});
};

// Age ranges of training groups must not overlap and nothing is cleaned up, so every group gets a one-year range
// no real age reaches that is unique per call.
let ageSequence = 0;

export const uniqueGroupAge = () => 1000 + ((Date.now() + ageSequence++) % 1_000_000_000);

const groupPaths = new Map<string, string>();

export const trainingGroupPath = (name: string) => {
    const path = groupPaths.get(name);
    if (!path) throw new Error(`membersApi: training group "${name}" was not created by this scenario`);
    return path;
};

export const createTrainingGroup = async (admin: ApiClient, name: string, trainerPath: string) => {
    const age = uniqueGroupAge();
    const groups = await admin.follow(await admin.root(), 'training-groups');
    const path = await admin.create(admin.templateTarget(groups, 'createTrainingGroup'), {
        name,
        trainerId: trainerPath.split('/').pop(),
        minAge: age,
        maxAge: age,
    });
    groupPaths.set(name, path);
    return path;
};

export const addTrainee = async (admin: ApiClient, groupPath: string, memberPath: string) =>
    admin.post(admin.templateTarget(await admin.get(groupPath), 'addTrainingGroupMember'), {memberId: memberPath.split('/').pop()});

// Initial trainees of a new group are placed asynchronously a moment after the group is created.
export const awaitTraineeCount = async (admin: ApiClient, groupPath: string, count: number) =>
    expect.poll(async () => embeddedOrMembers(await admin.get(groupPath)).length, {timeout: 15_000}).toBe(count);

const embeddedOrMembers = (group: Linked) => (group.members ?? []) as unknown[];

export const memberBalance = async (admin: ApiClient, memberPath: string) =>
    (await memberAccount(admin, memberPath)).balance as number;

const findListedMember = async (admin: ApiClient, lastName: string, firstName?: string) => {
    const members = await admin.follow(await admin.root(), 'members');
    const found = embeddedList(await admin.get(`${members._links!.self.href.replace(/\{[^}]*\}/g, "")}?q=${encodeURIComponent(lastName)}`))
        .find((member) => member.lastName === lastName && (!firstName || member.firstName === firstName));
    if (!found) throw new Error(`membersApi: member "${firstName ? `${firstName} ` : ''}${lastName}" not found`);
    return found;
};

const findMember = async (admin: ApiClient, lastName: string, firstName?: string) =>
    (await findListedMember(admin, lastName, firstName)).id as string;

export const findMemberPath = async (admin: ApiClient, lastName: string) => `/api/members/${await findMember(admin, lastName)}`;

export const findMemberIdByName = (admin: ApiClient, firstName: string, lastName: string) => findMember(admin, lastName, firstName);

export const findMemberHrefByName = async (admin: ApiClient, firstName: string, lastName: string) =>
    (await findListedMember(admin, lastName, firstName))._links.self.href as string;

export const splitName = (fullName: string) => {
    const [firstName, ...rest] = fullName.split(' ');
    return {firstName, lastName: rest.join(' ')};
};
