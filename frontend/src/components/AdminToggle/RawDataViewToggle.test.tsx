import {render, screen} from '@testing-library/react';
import {vi} from 'vitest';
import {RawDataViewToggle} from './RawDataViewToggle';
import {useIsAdmin} from '../../hooks/useIsAdmin';

vi.mock('../../hooks/useIsAdmin', () => ({useIsAdmin: vi.fn()}));
vi.mock('../../contexts/adminModeContext', () => ({
    useAdminMode: () => ({isAdminMode: false, toggleAdminMode: vi.fn()}),
}));

describe('RawDataViewToggle', () => {
    it.each([[true, 1], [false, 0]])('is offered to administrators only (isAdmin: %s)', (isAdmin, count) => {
        vi.mocked(useIsAdmin).mockReturnValue({isAdmin, isLoading: false});
        render(<RawDataViewToggle/>);
        expect(screen.queryAllByRole('button')).toHaveLength(count);
    });
});
