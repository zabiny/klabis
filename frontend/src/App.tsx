import {NotificationFeedPage} from './pages/notifications/NotificationFeedPage';
import {SYNC_OVERVIEW_ROUTE} from './pages/sync/syncRoutes';
import {NOTIFICATION_SETTINGS_ROUTE} from './pages/notifications/settingsRoutes';
import {SettingsPage} from './pages/notifications/SettingsPage';
import {ApplicationManagementPage} from './pages/application-management/ApplicationManagementPage';
import {APPLICATION_MANAGEMENT_ROUTE} from './pages/application-management/applicationManagementRoutes';
import {useEffect} from 'react';
import {Outlet, Route, Routes} from 'react-router-dom';
import {ErrorBoundary} from 'react-error-boundary';
import {ApplicationTimeProvider} from './contexts/ApplicationTimeProvider';
import {useAuth} from './contexts/authContext';
import Layout from './pages/Layout';
import LoginPage from './pages/LoginPage';
import {ThemeProvider} from "./theme/ThemeContext.tsx";
import {AdminModeProvider} from "./contexts/AdminModeContext.tsx";
import {useAdminMode} from "./contexts/adminModeContext.ts";
import ErrorFallback from './components/ErrorFallback';
import {GenericHalPage} from "./pages/GenericHalPage.tsx";
import HomePage from "./pages/HomePage.tsx";
import CalendarPage from "./pages/calendar/CalendarPage.tsx";
import CalendarItemDetailPage from "./pages/calendar/CalendarItemDetailPage.tsx";
import {SandplacePage} from "./pages/HalNavigatorPage.tsx";
import {EventsPage} from "./pages/events/EventsPage.tsx";
import {EventDetailPage} from "./pages/events/EventDetailPage.tsx";
import {RegistrationManagementPage} from "./pages/events/RegistrationManagementPage.tsx";
import {AccommodationListPage} from "./pages/events/AccommodationListPage.tsx";
import {RollCallPage} from "./pages/events/RollCallPage.tsx";
import {RegisteredListPage} from "./pages/events/RegisteredListPage.tsx";
import {TransportListPage} from "./pages/events/TransportListPage.tsx";
import {MemberAccountManagePage} from "./pages/finances/MemberAccountManagePage.tsx";
import {MembersPage} from "./pages/members/MembersPage.tsx";
import {MemberDetailPage} from "./pages/members/MemberDetailPage.tsx";
import {GroupsPage} from "./pages/groups/GroupsPage.tsx";
import {GroupDetailPage} from "./pages/groups/GroupDetailPage.tsx";
import {TrainingGroupsPage} from "./pages/training-groups/TrainingGroupsPage.tsx";
import {TrainingGroupDetailPage} from "./pages/training-groups/TrainingGroupDetailPage.tsx";
import {LegalGuardianDetailPage} from "./pages/legal-guardians/LegalGuardianDetailPage.tsx";
import {LegalGuardianGroupsPage} from "./pages/legal-guardian-groups/LegalGuardianGroupsPage.tsx";
import {LegalGuardianGroupDetailPage} from "./pages/legal-guardian-groups/LegalGuardianGroupDetailPage.tsx";
import {eventSettingsRoutes} from "./pages/event-settings/eventSettingsRoutes.tsx";
import {TagsPage} from "./pages/tags/TagsPage.tsx";
import {AttendanceOverviewPage} from "./pages/attendance/AttendanceOverviewPage.tsx";
import {SyncOverviewPage} from "./pages/sync/SyncOverviewPage.tsx";
import {MembershipFeesAdminPage} from "./pages/membership-fees/MembershipFeesAdminPage.tsx";
import {MembershipFeeTypeDetailPage} from "./pages/membership-fees/MembershipFeeTypeDetailPage.tsx";
import {FeeSelectionCampaignDetailPage} from "./pages/membership-fees/FeeSelectionCampaignDetailPage.tsx";
import {MembershipFeeGroupDetailPage} from "./pages/membership-fees/MembershipFeeGroupDetailPage.tsx";
import {MemberFeeHistoryPage} from "./pages/membership-fees/MemberFeeHistoryPage.tsx";
import PasswordSetupPage from "./pages/PasswordSetupPage";
import PasswordExpiredPage from "./pages/PasswordExpiredPage";
import {TokenRenewalOverlay} from "./components/UI/TokenRenewalOverlay.tsx";

// Protected route component
const ProtectedRoute = ({children}: { children: React.ReactNode }) => {
    const {isAuthenticated, isLoading, login} = useAuth();

    useEffect(() => {
        if (!isAuthenticated && !isLoading) {
            // Trigger OIDC authorization code flow — Spring will redirect to /login (React SPA)
            // after storing the OAuth2 authorization request state in session
            login();
        }
    }, [isAuthenticated, isLoading, login]);

    if (isLoading || !isAuthenticated) {
        return (
            <div className="flex items-center justify-center min-h-screen">
                <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-gray-900" />
            </div>
        );
    }

    return <>{children}</>;
};

// Wrapper component that checks admin mode and redirects to GenericHalPage if needed
const AdminModeAwareRoute = ({ allowedInAdminMode }: { allowedInAdminMode: boolean }) => {
    const { isAdminMode } = useAdminMode();

    if (isAdminMode && !allowedInAdminMode) {
        // In admin mode and route is not allowed - show GenericHalPage instead
        return <GenericHalPage />;
    }

    return <Outlet />;
};

function App() {
    return (
        <ErrorBoundary FallbackComponent={ErrorFallback}>
            <TokenRenewalOverlay/>
            <ThemeProvider>
                <AdminModeProvider>
                    <Routes>
                        {/* Public routes - no authentication required */}
                        <Route path="/password-setup" element={<PasswordSetupPage />} />
                        <Route path="/password-setup/request" element={<PasswordExpiredPage />} />
                        <Route path="/login" element={<LoginPage/>}/>

                        {/* Protected routes - authentication required */}
                        <Route path="/" element={
                            <ProtectedRoute>
                                <ApplicationTimeProvider>
                                    <Layout/>
                                </ApplicationTimeProvider>
                            </ProtectedRoute>
                        }>
                            {/* Vždy povolené trasy */}
                            <Route path="/sandplace" element={<SandplacePage/>}/>

                            {/* Trasy zakázané v admin módu */}
                            <Route element={<AdminModeAwareRoute allowedInAdminMode={false} />}>
                                <Route index path="/" element={<HomePage/>}/>
                                <Route path="/index.html" element={<HomePage/>}/>
                                <Route path="/calendar-items" element={<CalendarPage/>}/>
                                <Route path="/calendar-items/:id" element={<CalendarItemDetailPage/>}/>
                                <Route path="/members/:memberId/account" element={<MemberAccountManagePage/>}/>
                                <Route path="/members" element={<MembersPage/>}/>
                                <Route path="/members/:id" element={<MemberDetailPage/>}/>
                                <Route path="/members/:memberId/fee-history" element={<MemberFeeHistoryPage/>}/>
                                <Route path="/events" element={<EventsPage/>}/>
                                <Route path="/events/:id" element={<EventDetailPage/>}/>
                                <Route path="/events/:id/accommodation-list" element={<AccommodationListPage/>}/>
                                <Route path="/events/:id/roll-call" element={<RollCallPage/>}/>
                                <Route path="/events/:id/registered-list" element={<RegisteredListPage/>}/>
                                <Route path="/events/:id/transport-list" element={<TransportListPage/>}/>
                                <Route path="/events/:id/registration-management" element={<RegistrationManagementPage/>}/>
                                <Route path="/groups" element={<GroupsPage/>}/>
                                <Route path="/groups/:id" element={<GroupDetailPage/>}/>
                                <Route path="/training-groups" element={<TrainingGroupsPage/>}/>
                                <Route path="/training-groups/:id" element={<TrainingGroupDetailPage/>}/>
                                <Route path="/legal-guardians/:id" element={<LegalGuardianDetailPage/>}/>
                                <Route path="/legal-guardian-groups" element={<LegalGuardianGroupsPage/>}/>
                                <Route path="/legal-guardian-groups/:id" element={<LegalGuardianGroupDetailPage/>}/>
                                {eventSettingsRoutes}
                                <Route path={SYNC_OVERVIEW_ROUTE} element={<SyncOverviewPage/>}/>
                                <Route path="/attendance-overview" element={<AttendanceOverviewPage/>}/>
                                <Route path="/tags" element={<TagsPage/>}/>
                                <Route path="/notifications" element={<NotificationFeedPage/>}/>
                                <Route path={NOTIFICATION_SETTINGS_ROUTE} element={<SettingsPage/>}/>
                                <Route path={APPLICATION_MANAGEMENT_ROUTE} element={<ApplicationManagementPage/>}/>
                                <Route path="/membership-fee-types" element={<MembershipFeesAdminPage/>}/>
                                <Route path="/membership-fee-types/:id" element={<MembershipFeeTypeDetailPage/>}/>
                                <Route path="/fee-selection-campaigns/:id" element={<FeeSelectionCampaignDetailPage/>}/>
                                <Route path="/membership-fee-groups/:id" element={<MembershipFeeGroupDetailPage/>}/>
                            </Route>

                            {/* Catch-all - vždy povoleno (zachytí i ignorované routes v admin módu) */}
                            <Route path="*" element={<GenericHalPage/>}/>
                        </Route>
                    </Routes>
                </AdminModeProvider>
            </ThemeProvider>
        </ErrorBoundary>
    );
}

export default App;