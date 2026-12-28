import {Sun, Moon} from 'lucide-react'
import {useTheme} from '../../theme/themeContext'
import {labels} from '../../localization'
import {PillGroup} from '../UI'

interface ThemeToggleProps {
    className?: string
    variant?: 'icon' | 'segmented'
}

export const ThemeToggle = ({className = '', variant = 'icon'}: ThemeToggleProps) => {
    const {theme, toggleTheme, setTheme} = useTheme()

    if (variant === 'segmented') {
        return (
            <PillGroup
                ariaLabel={labels.ui.themeGroup}
                className={className}
                selectedValue={theme}
                onChange={setTheme}
                options={[
                    {value: 'light' as const, label: labels.ui.themeLight},
                    {value: 'dark' as const, label: labels.ui.themeDark},
                ]}
            />
        )
    }

    return (
        <button
            onClick={toggleTheme}
            className={`p-2.5 rounded-lg text-text-muted hover:text-text hover:bg-surface-hover transition-all duration-fast focus:outline-none focus:ring-2 focus:ring-primary focus:ring-offset-2 ${className}`}
            aria-label={theme === 'light' ? labels.ui.switchToDark : labels.ui.switchToLight}
            title={theme === 'light' ? labels.ui.switchToDark : labels.ui.switchToLight}
            type="button"
        >
            {theme === 'light' ? <Moon className="w-5 h-5" /> : <Sun className="w-5 h-5" />}
        </button>
    )
}

ThemeToggle.displayName = 'ThemeToggle'
