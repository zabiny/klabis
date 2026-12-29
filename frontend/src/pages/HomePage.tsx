import {useState} from 'react'
import {Link as RouterLink} from 'react-router-dom'
import {Calendar, ChevronRight, type LucideIcon, User, UserPen} from 'lucide-react'
import {Button, Card} from '../components/UI'
import {EventRegistrationDialog} from '../components/events/EventRegistrationDialog'
import {getActionVariant} from '../utils/actionVariants'
import type {Link} from '../api'
import {useRootNavigation} from "../hooks/useRootNavigation";
import {labels} from "../localization/labels";
import {formatDate} from "../utils/dateUtils";
import {useDashboard} from "../hooks/useDashboard";
import {useMyUpcomingRegistrations} from "../hooks/useMyUpcomingRegistrations";
import {toRoutePath} from '../api/apiPath';
import {UpcomingDeadlinesWidget} from "../components/dashboard/UpcomingDeadlinesWidget";
import {DashboardList, DashboardListItem} from "../components/dashboard/DashboardList";
import {usePageTitle} from '../hooks/usePageTitle.ts';

const containsRel = (menuItems: { rel: string }[], rel: string) => menuItems.some(item => item.rel === rel)

const QuickLink = ({to, icon: Icon, title, subtitle}: {to: string; icon: LucideIcon; title: string; subtitle: string}) => (
    <RouterLink to={to} className="group block hover:no-underline">
        <Card className="h-full p-4 transition-colors group-hover:border-primary">
            <div className="flex items-center gap-3">
                <div className="rounded-md bg-primary-subtle p-2 text-primary-subtle-text">
                    <Icon className="w-5 h-5" aria-hidden="true"/>
                </div>
                <div className="min-w-0 flex-1">
                    <div className="text-[15px] font-semibold text-text">{title}</div>
                    <div className="text-[13px] font-normal text-text-muted">{subtitle}</div>
                </div>
                <ChevronRight className="w-5 h-5 text-text-muted" aria-hidden="true"/>
            </div>
        </Card>
    </RouterLink>
)

const UserDashboard = ({profileHref, menuItems}: {
    profileHref: string | null;
    menuItems: { rel: string; href?: string }[]
}) => {
    const {data: dashboardData} = useDashboard()
    const upcomingRegistrationsHref = dashboardData?.upcomingRegistrationsHref
    const upcomingDeadlinesHref = dashboardData?.upcomingDeadlinesHref
    const [registrationTarget, setRegistrationTarget] = useState<Link | null>(null)
    const {items: registrationItems, refetch: refetchRegistrations} = useMyUpcomingRegistrations(upcomingRegistrationsHref)

    return (
        <div className="grid items-start gap-5 animate-fade-in lg:grid-cols-3">
            <div className="flex min-w-0 flex-col gap-5 lg:col-span-2">
                {upcomingRegistrationsHref && (
                    <DashboardList
                        title={labels.dashboard.myEvents}
                        footer={registrationItems.length > 0 && (
                            <RouterLink to="/events?registeredBy=me&time=budouci" className="text-sm font-medium text-link hover:underline">
                                {labels.dashboard.showAll}
                            </RouterLink>
                        )}
                    >
                        {registrationItems.length > 0 ? registrationItems.map((event) => {
                            const editLink = event.editRegistrationTarget ? {href: event.editRegistrationTarget} : undefined
                            return (
                                <DashboardListItem
                                    key={event.selfHref}
                                    to={toRoutePath(event.selfHref)}
                                    date={event.eventDate}
                                    name={event.name}
                                    subtitle={<>
                                        {event.location && <><span>{event.location}</span> · </>}
                                        <span className="num">{formatDate(event.eventDate)}</span>
                                    </>}
                                    trailing={editLink && (
                                        <Button
                                            variant={getActionVariant('editRegistration')}
                                            size="sm"
                                            className="shrink-0"
                                            title={labels.templates.editRegistration}
                                            onClick={(e) => {
                                                e.preventDefault()
                                                e.stopPropagation()
                                                setRegistrationTarget(editLink)
                                            }}
                                        >
                                            <UserPen className="w-4 h-4"/>
                                        </Button>
                                    )}
                                />
                            )
                        }) : (
                            <div className="flex flex-col items-center gap-2 px-6 py-10 text-center">
                                <div className="text-sm text-text-muted">{labels.dashboard.noUpcomingEvents}</div>
                                <RouterLink to="/events?time=budouci" className="text-sm font-medium text-link hover:underline">
                                    {labels.dashboard.browseClubEvents}
                                </RouterLink>
                            </div>
                        )}
                    </DashboardList>
                )}

                <UpcomingDeadlinesWidget upcomingDeadlinesHref={upcomingDeadlinesHref}/>
            </div>

            <div className={`order-first content-start gap-3 sm:grid sm:grid-cols-2 lg:order-none lg:grid-cols-1 ${profileHref ? 'grid' : 'hidden'}`}>
                {profileHref && (
                    <QuickLink to={profileHref} icon={User} title={labels.dashboard.myProfile}
                               subtitle={labels.dashboard.viewAndEditProfile}/>
                )}
                {containsRel(menuItems, 'events') && (
                    <div className="hidden sm:block">
                        <QuickLink to="/events" icon={Calendar} title={labels.dashboard.eventsPanelTitle}
                                   subtitle={labels.dashboard.eventsPanelSubtitle}/>
                    </div>
                )}
            </div>

            {registrationTarget && (
                <EventRegistrationDialog
                    key={registrationTarget.href}
                    registration={registrationTarget}
                    onClose={() => setRegistrationTarget(null)}
                    onChanged={refetchRegistrations}
                />
            )}
        </div>
    )
}

const HomePage = () => {
    const {data} = useRootNavigation()
    usePageTitle(data && labels.nav.home)
    const menuItems = data ?? []
    const profileHref = menuItems.find(item => item.rel === 'profile')?.href ?? null

    return <UserDashboard profileHref={profileHref} menuItems={menuItems}/>
}

export default HomePage
