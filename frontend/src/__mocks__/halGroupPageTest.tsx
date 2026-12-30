import type {ReactElement} from 'react';
import {render} from '@testing-library/react';
import {MemoryRouter} from 'react-router-dom';
import {QueryClientProvider} from '@tanstack/react-query';
import {vi} from 'vitest';
import {useHalPageData} from '../hooks/useHalPageData';
import {ToastProvider} from '../contexts/ToastContext.tsx';
import {createTestQueryClient, LocationProbe, ToastProbe} from './halDialogTest.tsx';
import {mockHalFormsTemplate} from './halData';
import {makePageData} from './pageData';
import type {HalFormsTemplate, HalResponse} from '../api';

export const MEMBER_OPTIONS = [
    {value: 'member-1', prompt: 'Petr Svoboda'},
    {value: 'member-2', prompt: 'Jana Nováková'},
    {value: 'member-3', prompt: 'Karel Dvořák'},
];

export const memberOptionsResponse = (url: string): unknown | undefined =>
    url.includes('/members/options') ? MEMBER_OPTIONS : undefined;

// Answers only the given candidate endpoint, so a picker shows options only when it follows the template's link
export const candidatesResponse = (href: string) => (url: string): unknown | undefined =>
    url.endsWith(href) ? MEMBER_OPTIONS : undefined;

export const candidatePickerTemplate = (href: string, overrides?: Partial<HalFormsTemplate>): HalFormsTemplate =>
    memberPickerTemplate({
        properties: [{name: 'memberId', prompt: 'Člen', type: 'MemberId', required: true, options: {link: {href}}}],
        ...overrides,
    });

export const memberPickerTemplate = (overrides?: Partial<HalFormsTemplate>): HalFormsTemplate => mockHalFormsTemplate({
    properties: [{
        name: 'memberId',
        prompt: 'Člen',
        type: 'MemberId',
        required: true,
        options: {link: {href: '/api/members/options'}},
    }],
    ...overrides,
});

export const confirmTemplate = (overrides?: Partial<HalFormsTemplate>): HalFormsTemplate => mockHalFormsTemplate({
    method: 'DELETE',
    target: undefined,
    properties: [],
    ...overrides,
});

// The DELETE templates of free group removal, leave and invitation cancellation carry this optional body field
export const reasonConfirmTemplate = (overrides?: Partial<HalFormsTemplate>): HalFormsTemplate => confirmTemplate({
    properties: [{name: 'reason', type: 'textarea', required: false}],
    ...overrides,
});

export const renderDetailPage = (
    page: ReactElement,
    resourceData: HalResponse | null,
    options: {pathname: string; refetch?: () => Promise<void>; isLoading?: boolean; error?: Error | null},
) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData,
        isLoading: options.isLoading ?? false,
        error: options.error ?? null,
        refetch: options.refetch ?? (async () => {}),
    }));
    const queryClient = createTestQueryClient();
    return render(
        <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={[options.pathname]}>
                <ToastProvider>
                    {page}
                    <ToastProbe/>
                    <LocationProbe/>
                </ToastProvider>
            </MemoryRouter>
        </QueryClientProvider>
    );
};

export const buildTrainingGroupDetail = (overrides?: Record<string, unknown>): HalResponse => ({
    id: 'tg-1',
    name: 'Tréninková skupina U10',
    ageRange: {minAge: 8, maxAge: 10},
    trainers: [],
    members: [],
    _links: {self: {href: '/api/training-groups/tg-1'}},
    ...overrides,
});

export const buildTrainee = (overrides?: Record<string, unknown>) => {
    const memberId = (overrides?.memberId as string | undefined) ?? 'member-2';
    return {
        memberId,
        joinedAt: '2025-01-15T00:00:00Z',
        _links: {
            self: {href: `/api/training-groups/tg-1/members/${memberId}`},
            member: {href: `/api/members/${memberId}`},
        },
        ...overrides,
    };
};
