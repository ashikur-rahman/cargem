import { useEffect } from "react";
import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import { SessionContext, type Session } from "@/lib/permissions";
import { useSessionQuery } from "@/features/auth/hooks";
import { bootstrapCsrf } from "@/features/auth/api";
import AppShell from "@/components/layout/AppShell";
import RequirePermission from "@/components/layout/RequirePermission";
import LoginPage from "@/routes/login/LoginPage";
import AccountSetupPage from "@/routes/login/AccountSetupPage";
import MorePage from "@/routes/more/MorePage";
import DashboardPage from "@/routes/dashboard/DashboardPage";
import UsersPage from "@/routes/admin/UsersPage";
import NewUserPage from "@/routes/admin/NewUserPage";
import UserDetailPage from "@/routes/admin/UserDetailPage";
import RolesPage from "@/routes/admin/RolesPage";
import RoleDetailPage from "@/routes/admin/RoleDetailPage";
import LeadsPage from "@/routes/crm/LeadsPage";
import NewLeadPage from "@/routes/crm/NewLeadPage";
import LeadPage from "@/routes/crm/LeadPage";
import LeadBoardPage from "@/routes/crm/LeadBoardPage";
import MyDayPage from "@/routes/crm/MyDayPage";
import ActivitiesPage from "@/routes/crm/ActivitiesPage";
import InboxPage from "@/routes/crm/InboxPage";
import WhatsAppIntakePage from "@/routes/crm/WhatsAppIntakePage";
import SalesReportsPage from "@/routes/crm/SalesReportsPage";
import ProfilePage from "@/routes/account/ProfilePage";
import TeamsPage from "@/routes/crm/TeamsPage";
import LeavePage from "@/routes/crm/LeavePage";
import CustomerPage from "@/routes/crm/CustomerPage";
import CustomersPage from "@/routes/crm/CustomersPage";
import DiaryPage from "@/routes/crm/DiaryPage";
import AssignmentPage from "@/routes/crm/AssignmentPage";
import EmailIntakePage from "@/routes/integrations/EmailIntakePage";
import LeadGatewayPage from "@/routes/integrations/LeadGatewayPage";
import WhatsAppPage from "@/routes/integrations/WhatsAppPage";
import DocumentTemplatesPage from "@/routes/settings/DocumentTemplatesPage";
import DocumentTemplatePage from "@/routes/settings/DocumentTemplatePage";
import ChatPage from "@/routes/chat/ChatPage";
import ChatMonitorPage from "@/routes/admin/ChatMonitorPage";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import NotFoundPage from "@/routes/errors/NotFoundPage";
import CustomerDocumentPage from "@/routes/public/CustomerDocumentPage";
import CustomerUploadPage from "@/routes/public/CustomerUploadPage";

/**
 * Application routes (UI_UX_SPECIFICATION §4).
 *
 * Only the routes delivered by MS-0 exist. Anything else renders a not-found page rather than a
 * blank screen. Route protection here is a usability measure; the API enforces access.
 */
export default function App() {
  const { data, isLoading } = useSessionQuery();
  const location = useLocation();

  useEffect(() => {
    // Acquire the CSRF cookie once at start so the first POST (login) succeeds.
    void bootstrapCsrf().catch(() => {
      /* the login form reports a real failure if it happens */
    });
  }, []);

  if (isLoading) {
    return (
      <div className="app-loading" role="status" aria-live="polite">
        Loading…
      </div>
    );
  }

  const session: Session | null = data
    ? {
        user: data.user,
        roles: data.roles,
        permissions: new Set(data.permissions),
      }
    : null;

  // A restricted session may only replace its password or enrol an authenticator (RestrictionPolicy).
  // Nothing else would load, so the set-up screen replaces every route until the step is done.
  if (data?.restriction && location.pathname !== "/login" && !location.pathname.startsWith("/d/")) {
    return <AccountSetupPage restriction={data.restriction} />;
  }

  return (
    <SessionContext.Provider value={session}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        {/* A customer link (ADR-120): public, outside the signed-in layout. */}
        <Route path="/d/:token" element={<CustomerDocumentPage />} />
        <Route path="/u/:token" element={<CustomerUploadPage />} />

        {/*
          All application routes sit inside one guarded layout route. The catch-all is deliberately
          *inside* that layout and after the known routes: a top-level "*" would shadow the guard
          and render "not found" for a protected URL instead of redirecting to sign-in, which also
          leaks whether a path exists.
        */}
        <Route
          element={
            session ? (
              <AppShell />
            ) : (
              <Navigate to={`/login?returnTo=${encodeURIComponent(location.pathname)}`} replace />
            )
          }
        >
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route path="/dashboard" element={<DashboardPage />} />
          {/* Every signed-in user, whatever their role: their own account only. */}
          <Route path="/account" element={<ProfilePage />} />
          {/* The phone's last tab: every page without a tab of its own (ADR-141). */}
          <Route path="/more" element={<MorePage />} />

          {/* CRM (M1 phase 3). New enquiry is declared before :publicId so it is not read as an id. */}
          <Route
            path="/crm/leads"
            element={
              <RequirePermission permission="crm.view_lead">
                <LeadsPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/reports"
            element={
              <RequirePermission permission="crm.assign_lead">
                <RequirePermission permission="reports.view">
                  <SalesReportsPage />
                </RequirePermission>
              </RequirePermission>
            }
          />
          <Route
            path="/crm/my-day"
            element={
              <RequirePermission permission="crm.view_lead">
                <MyDayPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/diary"
            element={
              <RequirePermission permission="diary.use">
                <DiaryPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/activities"
            element={
              <RequirePermission permission="crm.manage_activity">
                <ActivitiesPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/inbox"
            element={
              <RequirePermission permission="crm.view_lead">
                <InboxPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/whatsapp-intake"
            element={
              <RequirePermission permission="whatsapp.use">
                <RequirePermission permission="crm.assign_lead">
                  <WhatsAppIntakePage />
                </RequirePermission>
              </RequirePermission>
            }
          />
          <Route
            path="/crm/leads/board"
            element={
              <RequirePermission permission="crm.move_lead">
                <LeadBoardPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/teams"
            element={
              <RequirePermission permission="crm.assign_lead">
                <TeamsPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/leave"
            element={
              <RequirePermission permission="crm.assign_lead">
                <LeavePage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/assignment"
            element={
              <RequirePermission permission="crm.assign_lead">
                <AssignmentPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/leads/new"
            element={
              <RequirePermission permission="crm.view_lead">
                <NewLeadPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/leads/:publicId"
            element={
              <RequirePermission permission="crm.view_lead">
                <LeadPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/customers"
            element={
              <RequirePermission permission="customers.directory">
                <CustomersPage />
              </RequirePermission>
            }
          />
          <Route
            path="/crm/customers/:publicId"
            element={
              <RequirePermission permission="customers.view">
                <CustomerPage />
              </RequirePermission>
            }
          />

          {/* Integrations (M1 phase 4): received lead emails and the test mailbox. */}
          <Route
            path="/settings/integrations/email"
            element={
              <RequirePermission permission={["integrations.view", "crm.assign_lead"]}>
                <EmailIntakePage />
              </RequirePermission>
            }
          />

          {/* Lead API gateway (ADR-132): provider connectors and what they received. */}
          <Route
            path="/settings/integrations/gateway"
            element={
              <RequirePermission permission="integrations.view">
                <LeadGatewayPage />
              </RequirePermission>
            }
          />

          {/* The WhatsApp connection (ADR-160). */}
          <Route
            path="/settings/integrations/whatsapp"
            element={
              <RequirePermission permission="integrations.view">
                <WhatsAppPage />
              </RequirePermission>
            }
          />

          {/* Document templates (ADR-121): read with documents.read_templates; editing is checked again by the API. */}
          <Route
            path="/settings/documents"
            element={
              <RequirePermission permission="documents.read_templates">
                <DocumentTemplatesPage />
              </RequirePermission>
            }
          />
          <Route
            path="/settings/documents/:templateId"
            element={
              <RequirePermission permission="documents.read_templates">
                <DocumentTemplatePage />
              </RequirePermission>
            }
          />

          {/*
            Administration routes. Each is wrapped in a permission guard so an unauthorised user
            sees a clear 403 page rather than a screen that loads and then fails every request.
            The guard is a usability measure; the API independently refuses.
          */}
          <Route
            path="/admin/users"
            element={
              <RequirePermission permission="users.view">
                <UsersPage />
              </RequirePermission>
            }
          />
          <Route
            path="/admin/users/new"
            element={
              <RequirePermission permission="users.manage">
                <NewUserPage />
              </RequirePermission>
            }
          />
          <Route
            path="/admin/users/:userId"
            element={
              <RequirePermission permission="users.view">
                <UserDetailPage />
              </RequirePermission>
            }
          />
          <Route
            path="/admin/roles"
            element={
              <RequirePermission permission="roles.view">
                <RolesPage />
              </RequirePermission>
            }
          />
          <Route
            path="/admin/roles/:roleId"
            element={
              <RequirePermission permission="roles.view">
                <RoleDetailPage />
              </RequirePermission>
            }
          />

          {/* Internal chat (ADR-125): every role holds chat.use; monitoring is chat.monitor only. */}
          <Route
            path="/chat"
            element={
              <RequirePermission permission="chat.use">
                <ChatPage />
              </RequirePermission>
            }
          />
          <Route
            path="/admin/chat-monitor"
            element={
              <RequirePermission permission="chat.monitor">
                <ChatMonitorPage />
              </RequirePermission>
            }
          />
          <Route path="/403" element={<ForbiddenPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </SessionContext.Provider>
  );
}
