import '@testing-library/jest-dom';
import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {MemoryRouter} from 'react-router-dom';
import {vi} from 'vitest';
import {ApiError} from '../../api/apiError';
import type {HalResponse} from '../../api';
import {useHalPageData} from '../../hooks/useHalPageData';
import {makePageData} from '../../__mocks__/pageData';
import {mockHalFormsTemplate} from '../../__mocks__/halData';
import {QueryWrapper} from '../../__mocks__/queryWrapper.tsx';
import {labels} from '../../localization';
import {LegalGuardianDetailPage} from './LegalGuardianDetailPage';

vi.mock('../../hooks/useHalPageData', () => ({useHalPageData: vi.fn()}));

const navigateToResource = vi.fn();

const renderPage = (resourceData: HalResponse | null, extra?: {isLoading?: boolean; error?: ApiError}) => {
    vi.mocked(useHalPageData).mockReturnValue(makePageData({
        resourceData,
        isLoading: extra?.isLoading ?? false,
        error: extra?.error ?? null,
        refetch: async () => {},
        navigateToResource,
    }));
    return render(
        <QueryWrapper>
            <MemoryRouter>
                <LegalGuardianDetailPage/>
            </MemoryRouter>
        </QueryWrapper>
    );
};

const buildGuardian = (overrides?: Record<string, unknown>) => ({
    userId: 'u-1',
    loginName: 'EXT0001',
    firstName: 'Jana',
    lastName: 'Nováková',
    email: 'jana@example.com',
    phone: '+420777111222',
    _links: {self: {href: '/api/legal-guardians/u-1'}},
    _templates: {updateLegalGuardian: mockHalFormsTemplate({method: 'PATCH', target: '/api/legal-guardians/u-1', title: undefined, properties: []})},
    ...overrides,
});

describe('LegalGuardianDetailPage', () => {
    beforeEach(() => {
        vi.clearAllMocks();
    });

    it('shows name, login number, e-mail and phone', () => {
        renderPage(buildGuardian());
        expect(screen.getByRole('heading', {name: 'Jana Nováková'})).toBeInTheDocument();
        expect(screen.getByText('EXT0001')).toBeInTheDocument();
        expect(screen.getByText('jana@example.com')).toBeInTheDocument();
        expect(screen.getByText('+420777111222')).toBeInTheDocument();
    });

    it('offers the updateLegalGuardian form action', () => {
        renderPage(buildGuardian());
        expect(screen.getByRole('button', {name: labels.templates.updateLegalGuardian})).toBeInTheDocument();
    });

    it('hides the register-as-member button without the registerAsMember link', () => {
        renderPage(buildGuardian());
        expect(screen.queryByRole('button', {name: 'Registrovat jako člena'})).not.toBeInTheDocument();
    });

    it('opens member registration with the guardian taken over and the profile as the way back', async () => {
        renderPage(buildGuardian({
            _links: {
                self: {href: '/api/legal-guardians/u-1'},
                registerAsMember: {href: '/api/members'},
            },
        }));

        await userEvent.click(screen.getByRole('button', {name: 'Registrovat jako člena'}));

        expect(navigateToResource).toHaveBeenCalledWith({href: '/api/members'}, {
            state: {takeOverLegalGuardianId: 'u-1', returnTo: '/legal-guardians/u-1'},
        });
    });
});
