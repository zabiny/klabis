import type {ApiClient, FreeGroupPaths} from './fixtures';
import {embeddedList, memberIdentity, type Linked} from './halApi';

export const freeGroupPath = (groups: FreeGroupPaths, name: string) => {
    const path = groups[name];
    if (!path) throw new Error(`free group "${name}" was not created by a Given step`);
    return path;
};

export const createFreeGroup = async (owner: ApiClient, name: string) => {
    const groups = await owner.get('/api/groups');
    return owner.create(owner.templateTarget(groups, 'createGroup'), {name});
};

export const inviteToFreeGroup = async (owner: ApiClient, groupPath: string, invitees: ApiClient[]) => {
    const memberIds = await Promise.all(invitees.map(async (invitee) => (await memberIdentity(invitee)).id));
    const group = await owner.get(groupPath);
    await owner.post(owner.templateTarget(group, 'inviteMember'), {memberIds});
};

export const promoteToFreeGroupOwner = async (owner: ApiClient, groupPath: string, member: ApiClient) => {
    const {id} = await memberIdentity(member);
    const group = await owner.get(groupPath);
    await owner.post(owner.templateTarget(group, 'addGroupOwner'), {memberId: id});
};

export const pendingInvitationGroups = async (member: ApiClient) =>
    embeddedList(await member.get('/api/invitations/pending') as Linked).map((invitation) => invitation.groupName as string);

export const acceptInvitationToFreeGroup = async (member: ApiClient, groupName: string) => {
    const pending = embeddedList(await member.get('/api/invitations/pending') as Linked);
    const invitation = pending.find((candidate) => candidate.groupName === groupName);
    const accept = invitation?._links?.accept?.href;
    if (!accept) throw new Error(`no acceptable invitation to the free group "${groupName}"`);
    await member.post(accept, {});
};
