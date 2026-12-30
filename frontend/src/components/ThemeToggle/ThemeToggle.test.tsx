import {fireEvent, render, screen} from '@testing-library/react'
import {ThemeProvider} from '../../theme/ThemeContext'
import {ThemeToggle} from './ThemeToggle'
import {vi} from 'vitest';

// Mock window.matchMedia
Object.defineProperty(window, 'matchMedia', {
    writable: true,
    value: vi.fn().mockImplementation((query) => ({
        matches: query === '(prefers-color-scheme: dark)',
        media: query,
        onchange: null,
        addListener: vi.fn(),
        removeListener: vi.fn(),
        addEventListener: vi.fn(),
        removeEventListener: vi.fn(),
        dispatchEvent: vi.fn(),
    })),
})

// Mock localStorage
const mockLocalStorage: Record<string, string> = {}
Storage.prototype.getItem = vi.fn((key) => mockLocalStorage[key] || null)
Storage.prototype.setItem = vi.fn((key, value) => {
    mockLocalStorage[key] = value
})
Storage.prototype.removeItem = vi.fn((key) => {
    delete mockLocalStorage[key]
})

describe('ThemeToggle', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        Object.keys(mockLocalStorage).forEach((key) => delete mockLocalStorage[key])
    })

    const renderThemeToggle = (ui: React.ReactElement) => {
        return render(
            <ThemeProvider>
                {ui}
            </ThemeProvider>
        )
    }

    const light = () => screen.getByRole('button', {name: 'Světlý'})
    const dark = () => screen.getByRole('button', {name: 'Tmavý'})

    it('offers both themes in a named group', () => {
        renderThemeToggle(<ThemeToggle/>)

        expect(screen.getByRole('group', {name: 'Vzhled'})).toContainElement(light())
        expect(screen.getByRole('group', {name: 'Vzhled'})).toContainElement(dark())
    })

    it('marks the current theme and switches to the chosen one, saving the choice', () => {
        mockLocalStorage.theme = 'light'
        renderThemeToggle(<ThemeToggle/>)
        expect(light()).toHaveAttribute('aria-pressed', 'true')

        fireEvent.click(dark())

        expect(dark()).toHaveAttribute('aria-pressed', 'true')
        expect(light()).toHaveAttribute('aria-pressed', 'false')
        expect(document.documentElement).toHaveClass('dark')
        expect(mockLocalStorage.theme).toBe('dark')
    })

    it('switches back to the light theme', () => {
        mockLocalStorage.theme = 'dark'
        renderThemeToggle(<ThemeToggle/>)
        expect(dark()).toHaveAttribute('aria-pressed', 'true')

        fireEvent.click(light())

        expect(light()).toHaveAttribute('aria-pressed', 'true')
        expect(document.documentElement).not.toHaveClass('dark')
        expect(mockLocalStorage.theme).toBe('light')
    })
})
