import {Alert, Spinner} from '../UI'
import {describeError, labels} from '../../localization'
import {SidebarLink} from './SidebarLink.tsx'
import type {NavigationMenuProps} from './types.ts'

export const Sidebar = ({menuItems, isLoading, error}: NavigationMenuProps) => {
    const mainItems = menuItems.filter(item => item.section === 'main')
    const adminItems = menuItems.filter(item => item.section === 'admin')

    return (
        <aside className="fixed left-0 top-16 h-[calc(100vh-4rem)] w-60 bg-white dark:bg-zinc-900 border-r border-zinc-200 dark:border-zinc-800 shadow-sm z-30 flex flex-col">
            <nav className="flex flex-col px-3 py-4 gap-1 overflow-y-auto flex-1">
                <p className="px-2 pb-2 text-[11px] font-semibold text-zinc-400 dark:text-zinc-500 uppercase tracking-wide">{labels.ui.navigation}</p>
                {isLoading ? (
                    <div className="flex items-center gap-3 px-4 py-3 text-text-tertiary text-sm">
                        <Spinner size="sm"/>
                        {labels.errors.loadingMenu}
                    </div>
                ) : error ? (
                    <Alert severity="error" className="m-3 text-sm">
                        {labels.ui.menuLoadError}: {describeError(error)}
                    </Alert>
                ) : menuItems.length > 0 ? (
                    <>
                        {mainItems.map((item) => <SidebarLink key={item.rel} item={item}/>)}
                        {adminItems.length > 0 && (
                            <>
                                <p className="px-2 pt-4 pb-2 text-[11px] font-semibold text-zinc-400 dark:text-zinc-500 uppercase tracking-wide">{labels.ui.navAdminSection}</p>
                                {adminItems.map((item) => <SidebarLink key={item.rel} item={item}/>)}
                            </>
                        )}
                    </>
                ) : (
                    <div className="text-text-tertiary text-sm px-4 py-3">
                        {labels.ui.noMenuAvailable}
                    </div>
                )}
            </nav>

            <div className="p-4 border-t border-zinc-200 dark:border-zinc-800">
                <div className="text-xs">
                    <div className="font-semibold text-zinc-500 dark:text-zinc-400 mb-0.5">{labels.ui.appName}</div>
                    <div className="text-zinc-400 dark:text-zinc-500">{labels.ui.appVersion}</div>
                </div>
            </div>
        </aside>
    )
}
