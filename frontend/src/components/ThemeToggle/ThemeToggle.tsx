import {useTheme} from '../../theme/themeContext'
import {labels} from '../../localization'
import {PillGroup} from '../UI'

interface ThemeToggleProps {
    className?: string
}

export const ThemeToggle = ({className = ''}: ThemeToggleProps) => {
    const {theme, setTheme} = useTheme()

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

ThemeToggle.displayName = 'ThemeToggle'
