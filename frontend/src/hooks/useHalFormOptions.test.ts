import type {ReactNode} from 'react';
import React from 'react';
import {renderHook, waitFor} from '@testing-library/react';
import {QueryClient, QueryClientProvider} from '@tanstack/react-query';
import {localizeEnumOptions, useHalFormOptions} from './useHalFormOptions';
import type {HalFormsOption} from '../api';
import {createMockResponse} from '../__mocks__/mockFetch';
import {type Mock, vi} from 'vitest';

// Mock dependencies
vi.mock('../api/klabisUserManager', () => ({
    klabisAuthUserManager: {
        getUser: vi.fn().mockReturnValue({
            access_token: 'test-token',
            token_type: 'Bearer',
        }),
    },
}));

describe('useHalFormOptions', () => {
    let queryClient: QueryClient;
    let fetchSpy: Mock;

    beforeEach(() => {
        queryClient = new QueryClient({
            defaultOptions: {
                queries: {retry: false, gcTime: 0},
            },
        });
        vi.clearAllMocks();
        // Mock global fetch
        fetchSpy = vi.fn() as Mock;
        (globalThis as Record<string, unknown>).fetch = fetchSpy;
    });

    afterEach(() => {
        delete (globalThis as Record<string, unknown>).fetch;
    });

    const createWrapper = () => {
        return ({children}: { children: ReactNode }) =>
            React.createElement(QueryClientProvider, {client: queryClient}, children);
    };

    describe('Inline Options', () => {
        it('should return inline options immediately with no loading', () => {
            const inlineOptions: HalFormsOption = {
                inline: ['Option 1', 'Option 2', 'Option 3'],
            };

            const {result} = renderHook(() => useHalFormOptions(inlineOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([
                {value: 'Option 1', label: 'Option 1'},
                {value: 'Option 2', label: 'Option 2'},
                {value: 'Option 3', label: 'Option 3'},
            ]);
        });

        it('should handle inline options with objects containing value and prompt', () => {
            const inlineOptions: HalFormsOption = {
                inline: [
                    {value: 'val1', prompt: 'Display 1'},
                    {value: 'val2', prompt: 'Display 2'},
                ],
            };

            const {result} = renderHook(() => useHalFormOptions(inlineOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([
                {value: 'val1', label: 'Display 1'},
                {value: 'val2', label: 'Display 2'},
            ]);
        });

        it('should handle inline numeric options', () => {
            const inlineOptions: HalFormsOption = {
                inline: [1, 2, 3],
            };

            const {result} = renderHook(() => useHalFormOptions(inlineOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([
                {value: '1', label: '1'},
                {value: '2', label: '2'},
                {value: '3', label: '3'},
            ]);
        });

        it('should handle empty inline options', () => {
            const inlineOptions: HalFormsOption = {
                inline: [],
            };

            const {result} = renderHook(() => useHalFormOptions(inlineOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([]);
        });
    });

    describe('Enum option localisation (backend sends values only)', () => {
        it.each([
            ['Gender', {MALE: 'Muž', FEMALE: 'Žena'}],
            ['SiUsage', {NOT_USED: 'Nepoužívá se', OPTIONAL: 'Volitelný', REQUIRED: 'Povinný'}],
            ['TransportMode', {NONE: 'Bez dopravy', CLUB_BUS: 'Společná'}],
            ['DeactivationReason', {ODHLASKA: 'Odhlášení', PRESTUP: 'Přestup', OTHER: 'Jiný důvod'}],
            ['SyncResolution', {
                INWARD: 'Převzít z externího systému',
                OUTWARD: 'Zapsat do externího systému',
                ACCEPT_DIVERGENCE: 'Ponechat obě verze',
            }],
            // an authority without a translation keeps the raw value
            ['Authority', {
                'MEMBERS:MANAGE': 'Správa členů',
                'SYNC:MANAGE': 'Správa synchronizace',
                'SYSTEM:ADMINISTRATOR': 'SYSTEM:ADMINISTRATOR',
            }],
        ])('should localise the values of type %s', (type, translations) => {
            const {result} = renderHook(
                () => useHalFormOptions({inline: Object.keys(translations)}, {type}),
                {wrapper: createWrapper()},
            );

            expect(result.current.options).toEqual(
                Object.entries(translations).map(([value, label]) => ({value, label})),
            );
        });

        it('should leave values without a translation mapping untouched', () => {
            const {result} = renderHook(
                () => useHalFormOptions({inline: ['AM', 'A1', 'B']}, {type: 'DrivingLicenseGroup'}),
                {wrapper: createWrapper()},
            );

            expect(result.current.options).toEqual([
                {value: 'AM', label: 'AM'},
                {value: 'A1', label: 'A1'},
                {value: 'B', label: 'B'},
            ]);
        });

        it('should keep the server-provided prompt for an inline option with no translation', () => {
            const {result} = renderHook(
                () => useHalFormOptions(
                    {inline: [{value: 'X', prompt: 'Server text'}]},
                    {type: 'DeactivationReason'},
                ),
                {wrapper: createWrapper()},
            );

            expect(result.current.options).toEqual([
                {value: 'X', label: 'Server text'},
            ]);
        });

        it('should not localise options of a non-enum type', () => {
            const {result} = renderHook(
                () => useHalFormOptions({inline: ['MALE', 'OTHER']}, {type: 'text'}),
                {wrapper: createWrapper()},
            );

            expect(result.current.options.map(o => o.label)).toEqual(['MALE', 'OTHER']);
        });

        it('should not touch options when the property context is absent', () => {
            const {result} = renderHook(
                () => useHalFormOptions({inline: ['MALE', 'FEMALE']}),
                {wrapper: createWrapper()},
            );

            expect(result.current.options).toEqual([
                {value: 'MALE', label: 'MALE'},
                {value: 'FEMALE', label: 'FEMALE'},
            ]);
        });
    });

    describe('Link Options', () => {
        it('should fetch options from link successfully', async () => {
            const mockData = ['Option 1', 'Option 2'];
            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData));

            const linkOptions: HalFormsOption = {
                link: {href: '/api/form-options'},
            };

            const {result} = renderHook(() => useHalFormOptions(linkOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(true);
            expect(result.current.options).toEqual([]);

            await waitFor(() => {
                expect(result.current.isLoading).toBe(false);
            });

            expect(result.current.options).toEqual([
                {value: 'Option 1', label: 'Option 1'},
                {value: 'Option 2', label: 'Option 2'},
            ]);
            // authorizedFetch now prepends /api to relative URLs
            expect(fetchSpy).toHaveBeenCalledWith(
                '/api/form-options',
                expect.objectContaining({
                    headers: expect.objectContaining({
                        'Authorization': expect.stringContaining('Bearer'),
                    }),
                })
            );
        });

        it('should handle error when fetching link options', async () => {
            const mockError = new Error('HTTP 500: Server Error');
            fetchSpy.mockRejectedValue(mockError);

            const linkOptions: HalFormsOption = {
                link: {href: '/api/form-options'},
            };

            const {result} = renderHook(() => useHalFormOptions(linkOptions), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.error).not.toBeNull();
            });

            expect(result.current.options).toEqual([]);
        });

        it('should keep the server-provided prompt for a link option with no translation', async () => {
            const mockData = [{value: 'X', prompt: 'Server text'}];
            fetchSpy.mockResolvedValueOnce(createMockResponse(mockData));

            const linkOptions: HalFormsOption = {
                link: {href: '/api/deactivation-reasons'},
            };

            const {result} = renderHook(
                () => useHalFormOptions(linkOptions, {type: 'DeactivationReason'}),
                {wrapper: createWrapper()},
            );

            await waitFor(() => {
                expect(result.current.isLoading).toBe(false);
            });

            expect(result.current.options).toEqual([
                {value: 'X', label: 'Server text'},
            ]);
        });

        it('should fetch options again when URL changes', async () => {
            const mockData1 = ['Option 1'];
            const mockData2 = ['Option 2'];

            fetchSpy
                .mockResolvedValueOnce(createMockResponse(mockData1))
                .mockResolvedValueOnce(createMockResponse(mockData2));

            let linkOptions: HalFormsOption = {
                link: {href: '/api/options-1'},
            };

            const {result, rerender} = renderHook(() => useHalFormOptions(linkOptions), {
                wrapper: createWrapper(),
            });

            await waitFor(() => {
                expect(result.current.isLoading).toBe(false);
            });

            expect(result.current.options).toEqual([{value: 'Option 1', label: 'Option 1'}]);
            expect(fetchSpy).toHaveBeenCalledTimes(1);

            // Change URL
            linkOptions = {link: {href: '/api/options-2'}};
            rerender();

            await waitFor(() => {
                expect(result.current.options).toEqual([{value: 'Option 2', label: 'Option 2'}]);
            });

            expect(fetchSpy).toHaveBeenCalledTimes(2);
        });
    });

    describe('Undefined or Missing Options', () => {
        it('should return empty options when option definition is undefined', () => {
            const {result} = renderHook(() => useHalFormOptions(undefined), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([]);
            expect(result.current.error).toBeNull();
        });

        it('should return empty options when option definition is empty object', () => {
            const emptyOptions: HalFormsOption = {};

            const {result} = renderHook(() => useHalFormOptions(emptyOptions), {
                wrapper: createWrapper(),
            });

            expect(result.current.isLoading).toBe(false);
            expect(result.current.options).toEqual([]);
            expect(result.current.error).toBeNull();
        });
    });

    describe('Loading States', () => {
        it('should handle response that is not JSON', async () => {
            const mockResponse = {
                ok: true,
                json: vi.fn().mockRejectedValue(new Error('Invalid JSON')),
                clone: () => ({
                    text: vi.fn().mockResolvedValue('invalid'),
                }),
            } as unknown as Response;
            fetchSpy.mockResolvedValue(mockResponse);

            const linkOptions: HalFormsOption = {
                link: {href: '/api/bad-json-options'},
            };

            const {result} = renderHook(() => useHalFormOptions(linkOptions), {
                wrapper: createWrapper(),
            });

            // Wait for the error to be caught and loading to complete
            await waitFor(
                () => {
                    expect(result.current.error).not.toBeNull();
                },
                {timeout: 3000}
            );

            expect(result.current.options).toEqual([]);
            expect(fetchSpy).toHaveBeenCalled();
        });
    });
});

describe('localizeEnumOptions by input type', () => {
    it('translates CoParticipationRuleType options', () => {
        const result = localizeEnumOptions(
            [{value: 'PERCENTAGE', label: 'PERCENTAGE'}, {value: 'FIXED_AMOUNT', label: 'FIXED_AMOUNT'}],
            {type: 'CoParticipationRuleType'}
        );
        expect(result.map(o => o.label)).toEqual(['Procento', 'Fixní částka']);
    });

    it('leaves options untranslated for an unmapped type', () => {
        const options = [{value: 'PERCENTAGE', label: 'PERCENTAGE'}];
        expect(localizeEnumOptions(options, {type: 'text'})).toEqual(options);
    });
});
