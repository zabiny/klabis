import {render, screen} from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import {vi} from 'vitest'
import {useMediaQuery} from '../../hooks/useMediaQuery'
import {KlabisTable} from './KlabisTable'
import {TableCell} from './TableCell'

vi.mock('../../hooks/useMediaQuery', () => ({useMediaQuery: vi.fn()}))

const data = [{id: 1, name: 'Alice'}]

describe.each([
    {view: 'table', mobile: false},
    {view: 'card', mobile: true},
])('KlabisTable clickable row in $view view', ({mobile}) => {
    const onRowClick = vi.fn()
    const onAction = vi.fn()

    beforeEach(() => {
        vi.clearAllMocks()
        vi.mocked(useMediaQuery).mockReturnValue(mobile)
        render(
            <KlabisTable data={data} onRowClick={onRowClick}>
                <TableCell column="name">Name</TableCell>
                <TableCell column="actions" dataRender={() => (
                    <>
                        <button type="button" onClick={onAction}>Run</button>
                        <a href="#target" onClick={onAction}>Open link</a>
                    </>
                )}>Actions</TableCell>
            </KlabisTable>
        )
    })

    it.each([
        ['button', 'Run', '{Enter}'],
        ['button', 'Run', ' '],
        ['link', 'Open link', '{Enter}'],
    ])('runs the %s "%s" on key "%s" without opening the row', async (role, name, key) => {
        screen.getByRole(role, {name}).focus()

        await userEvent.keyboard(key)

        expect(onAction).toHaveBeenCalledTimes(1)
        expect(onRowClick).not.toHaveBeenCalled()
    })

    it('does not open the row when an action is clicked', async () => {
        await userEvent.click(screen.getByRole('button', {name: 'Run'}))

        expect(onAction).toHaveBeenCalledTimes(1)
        expect(onRowClick).not.toHaveBeenCalled()
    })

    it.each(['{Enter}', ' '])('opens the focused row on key "%s"', async (key) => {
        screen.getByText('Alice').closest<HTMLElement>('[tabindex="0"]')!.focus()

        await userEvent.keyboard(key)

        expect(onRowClick).toHaveBeenCalledTimes(1)
        expect(onRowClick).toHaveBeenCalledWith(data[0])
    })

    it('opens the row on click of its content', async () => {
        await userEvent.click(screen.getByText('Alice'))

        expect(onRowClick).toHaveBeenCalledTimes(1)
        expect(onRowClick).toHaveBeenCalledWith(data[0])
    })
})
