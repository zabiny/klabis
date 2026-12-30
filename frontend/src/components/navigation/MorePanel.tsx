import {useId} from 'react'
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
            </div>
        </Modal>
    )
}
