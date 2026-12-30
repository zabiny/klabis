import {useId} from 'react'
import {Link} from 'react-router-dom'
import {LogOut} from 'lucide-react'
import {Button} from '../UI/Button.tsx'
import {Modal} from '../UI/Modal.tsx'
import {ThemeToggle} from '../ThemeToggle/ThemeToggle.tsx'
import {useAuth} from '../../contexts/authContext'
import {labels} from '../../localization'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import type {NavigationItem} from '../../hooks/useRootNavigation'
import {getNavIcon} from './navIcons.ts'

interface MorePanelProps {
    isOpen: boolean
    onClose: () => void
    destinations: NavigationItem[]
}

const DestinationList = ({destinations, labelledBy}: {destinations: NavigationItem[]; labelledBy?: string}) => (
    <ul className="flex flex-col" aria-labelledby={labelledBy}>
        {destinations.map(item => {
            const Icon = getNavIcon(item.rel)
            return (
                <li key={item.rel}>
                    <Link to={item.href} state={MENU_NAVIGATION_STATE}
                          className="flex items-center gap-3 min-h-11 px-2 rounded-md text-sm font-medium text-text hover:text-text hover:bg-surface-hover hover:no-underline">
                        <Icon className="w-[18px] h-[18px] flex-none text-text-muted"/>
                        {item.label}
                    </Link>
                </li>
            )
        })}
    </ul>
)

const LogoutButton = () => {
    const {logout} = useAuth()
    return (
        <Button variant="danger-ghost" className="w-full !min-h-11 mt-2" startIcon={<LogOut size={16}/>}
                onClick={() => void logout()}>
            {labels.buttons.logout}
        </Button>
    )
}

export const MorePanel = ({isOpen, onClose, destinations}: MorePanelProps) => {
    const adminHeadingId = useId()
    const everydayDestinations = destinations.filter(item => item.section === 'main')
    const adminDestinations = destinations.filter(item => item.section === 'admin')

    return (
        <Modal isOpen={isOpen} onClose={onClose} title={labels.ui.navMore} closeOnOutsideClick>
            <div className="pb-[env(safe-area-inset-bottom)]">
                {everydayDestinations.length > 0 && <DestinationList destinations={everydayDestinations}/>}
                {adminDestinations.length > 0 && (
                    <>
                        <h3 id={adminHeadingId}
                            className="px-2 pt-4 pb-2 text-xs font-semibold text-text-muted uppercase tracking-wide">
                            {labels.ui.navAdminSection}
                        </h3>
                        <DestinationList destinations={adminDestinations} labelledBy={adminHeadingId}/>
                    </>
                )}
                <div className="mt-3 pt-2 border-t border-border">
                    <div className="flex items-center justify-between gap-3 min-h-11 px-2">
                        <span className="text-sm font-medium">{labels.ui.themeGroup}</span>
                        {/* The pills keep their look; only their tap target grows to the row height. */}
                        <div className="[&_button]:relative [&_button]:after:absolute [&_button]:after:inset-x-0 [&_button]:after:-inset-y-[9px]">
                            <ThemeToggle/>
                        </div>
                    </div>
                    <LogoutButton/>
                </div>
            </div>
        </Modal>
    )
}
