import {Link} from 'react-router-dom'
import {Modal} from '../UI/Modal.tsx'
import {labels} from '../../localization'
import {MENU_NAVIGATION_STATE} from '../../contexts/navigationOrigin'
import type {NavigationItem} from '../../hooks/useRootNavigation'
import {getNavIcon} from './navIcons.ts'

interface MorePanelProps {
    isOpen: boolean
    onClose: () => void
    destinations: NavigationItem[]
}

const DestinationList = ({destinations}: {destinations: NavigationItem[]}) => (
    <ul className="flex flex-col">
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

export const MorePanel = ({isOpen, onClose, destinations}: MorePanelProps) => (
    <Modal isOpen={isOpen} onClose={onClose} title={labels.ui.navMore} closeOnOutsideClick>
        <div className="pb-[env(safe-area-inset-bottom)]">
            <DestinationList destinations={destinations}/>
        </div>
    </Modal>
)
