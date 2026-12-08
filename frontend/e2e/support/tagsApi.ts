import type {ApiClient} from './fixtures';

type AssignedTag = {id: string; name: string};

const tagIdsOf = async (api: ApiClient, names: string[], objectType: 'EVENT' | 'CALENDAR_ITEM') => {
    const options = await api.get(`/api/tags/options?objectType=${objectType}`) as unknown as Array<{value: string; prompt: string}>;
    return names.map((name) => {
        const option = options.find((candidate) => candidate.prompt === name);
        if (!option) throw new Error(`tagsApi: tag "${name}" is not offered for ${objectType}`);
        return option.value;
    });
};

// The admin holds TAGS:ASSIGN over every tag, so the tags are replaced as a whole; tags already attached are kept.
export const attachEventTags = async (admin: ApiClient, eventId: string, names: string[]) => {
    const attached = await admin.get(`/api/tags/assigned/EVENT/${eventId}`) as unknown as AssignedTag[];
    const tagIds = [...attached.map((tag) => tag.id), ...await tagIdsOf(admin, names, 'EVENT')];
    await admin.put(`/api/events/${eventId}/tags`, {tagIds});
};

export const attachCalendarItemTags = async (admin: ApiClient, calendarItemId: string, names: string[]) => {
    const attached = await admin.get(`/api/tags/assigned/CALENDAR_ITEM/${calendarItemId}`) as unknown as AssignedTag[];
    const tagIds = [...attached.map((tag) => tag.id), ...await tagIdsOf(admin, names, 'CALENDAR_ITEM')];
    await admin.put(`/api/calendar-items/${calendarItemId}/tags`, {tagIds});
};
