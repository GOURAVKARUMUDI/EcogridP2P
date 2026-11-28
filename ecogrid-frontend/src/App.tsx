import { Routes, Route, Navigate } from "react-router-dom";
import { Toaster } from "sonner";
import { ProtectedRoute } from "@/routes/ProtectedRoute";
import { useTheme } from "@/context/ThemeContext";
import { useAuth } from "@/context/AuthContext";
import { roleHomePath } from "@/routes/roleHome";

import LandingPage from "@/pages/LandingPage";
import LoginPage from "@/pages/LoginPage";
import RegisterPage from "@/pages/RegisterPage";
import ForbiddenPage from "@/pages/ForbiddenPage";

// Admin Console (ADMIN only) — enterprise control center.
import AdminOverviewPage from "@/pages/admin/AdminOverviewPage";
import AdminUsersPage from "@/pages/admin/AdminUsersPage";
import AdminGridNodesPage from "@/pages/admin/AdminGridNodesPage";
import AdminListingsPage from "@/pages/admin/AdminListingsPage";
import AdminTradesPage from "@/pages/admin/AdminTradesPage";
import AdminSettlementsPage from "@/pages/admin/AdminSettlementsPage";
import AdminTelemetryPage from "@/pages/admin/AdminTelemetryPage";
import AdminServiceHealthPage from "@/pages/admin/AdminServiceHealthPage";
import AdminSecurityPage from "@/pages/admin/AdminSecurityPage";
import AdminSystemConfigPage from "@/pages/admin/AdminSystemConfigPage";

// Prosumer (PROSUMER only) — personal energy management platform.
import ProsumerDashboardPage from "@/pages/prosumer/ProsumerDashboardPage";
import ProsumerEnergyPage from "@/pages/prosumer/ProsumerEnergyPage";
import ProsumerTelemetryPage from "@/pages/prosumer/ProsumerTelemetryPage";
import ProsumerSellPage from "@/pages/prosumer/ProsumerSellPage";
import ProsumerListingsPage from "@/pages/prosumer/ProsumerListingsPage";
import ProsumerTradesPage from "@/pages/prosumer/ProsumerTradesPage";
import ProsumerSettlementsPage from "@/pages/prosumer/ProsumerSettlementsPage";
import ProsumerGridNodePage from "@/pages/prosumer/ProsumerGridNodePage";
import ProsumerProfilePage from "@/pages/prosumer/ProsumerProfilePage";

// Buyer (BUYER only) — energy marketplace.
import BuyerMarketplacePage from "@/pages/buyer/BuyerMarketplacePage";
import BuyerOptimizerPage from "@/pages/buyer/BuyerOptimizerPage";
import BuyerOrdersPage from "@/pages/buyer/BuyerOrdersPage";
import BuyerTradesPage from "@/pages/buyer/BuyerTradesPage";
import BuyerUsagePage from "@/pages/buyer/BuyerUsagePage";
import BuyerTransactionsPage from "@/pages/buyer/BuyerTransactionsPage";
import BuyerProfilePage from "@/pages/buyer/BuyerProfilePage";

// Operator (OPERATOR only) — live grid control room.
import WalletPage from "@/pages/shared/WalletPage";
import OperatorOperationsPage from "@/pages/operator/OperatorOperationsPage";
import OperatorGridNodesPage from "@/pages/operator/OperatorGridNodesPage";
import OperatorTelemetryPage from "@/pages/operator/OperatorTelemetryPage";
import OperatorEnergyFlowPage from "@/pages/operator/OperatorEnergyFlowPage";
import OperatorTradesPage from "@/pages/operator/OperatorTradesPage";
import OperatorSettlementsPage from "@/pages/operator/OperatorSettlementsPage";
import OperatorAlertsPage from "@/pages/operator/OperatorAlertsPage";
import OperatorSystemStatusPage from "@/pages/operator/OperatorSystemStatusPage";

/** Signed in but hit "/", "/login", or "/register" — send them straight to their role's console. */
function RedirectIfAuthenticated({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, prosumer } = useAuth();
  if (isAuthenticated && prosumer) {
    return <Navigate to={roleHomePath(prosumer.role)} replace />;
  }
  return <>{children}</>;
}

export default function App() {
  const { theme } = useTheme();

  return (
    <>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<RedirectIfAuthenticated><LoginPage /></RedirectIfAuthenticated>} />
        <Route path="/register" element={<RedirectIfAuthenticated><RegisterPage /></RedirectIfAuthenticated>} />
        <Route path="/403" element={<ForbiddenPage />} />

        {/* ADMIN — /admin/* */}
        <Route path="/admin" element={<Navigate to="/admin/overview" replace />} />
        <Route path="/admin/overview" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminOverviewPage /></ProtectedRoute>} />
        <Route path="/admin/users" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminUsersPage /></ProtectedRoute>} />
        <Route path="/admin/grid-nodes" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminGridNodesPage /></ProtectedRoute>} />
        <Route path="/admin/listings" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminListingsPage /></ProtectedRoute>} />
        <Route path="/admin/trades" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminTradesPage /></ProtectedRoute>} />
        <Route path="/admin/settlements" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminSettlementsPage /></ProtectedRoute>} />
        <Route path="/admin/telemetry" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminTelemetryPage /></ProtectedRoute>} />
        <Route path="/admin/service-health" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminServiceHealthPage /></ProtectedRoute>} />
        <Route path="/admin/security" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminSecurityPage /></ProtectedRoute>} />
        <Route path="/admin/system-config" element={<ProtectedRoute allowedRoles={["ADMIN"]}><AdminSystemConfigPage /></ProtectedRoute>} />

        {/* PROSUMER — /prosumer/* */}
        <Route path="/prosumer" element={<Navigate to="/prosumer/dashboard" replace />} />
        <Route path="/prosumer/dashboard" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerDashboardPage /></ProtectedRoute>} />
        <Route path="/prosumer/energy" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerEnergyPage /></ProtectedRoute>} />
        <Route path="/prosumer/telemetry" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerTelemetryPage /></ProtectedRoute>} />
        <Route path="/prosumer/sell" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerSellPage /></ProtectedRoute>} />
        <Route path="/prosumer/optimizer" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><BuyerOptimizerPage /></ProtectedRoute>} />
        <Route path="/prosumer/listings" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerListingsPage /></ProtectedRoute>} />
        <Route path="/prosumer/trades" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerTradesPage /></ProtectedRoute>} />
        <Route path="/prosumer/settlements" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerSettlementsPage /></ProtectedRoute>} />
        <Route path="/prosumer/wallet" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><WalletPage /></ProtectedRoute>} />
        <Route path="/prosumer/grid-node" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerGridNodePage /></ProtectedRoute>} />
        <Route path="/prosumer/profile" element={<ProtectedRoute allowedRoles={["PROSUMER"]}><ProsumerProfilePage /></ProtectedRoute>} />

        {/* BUYER — /buyer/* */}
        <Route path="/buyer" element={<Navigate to="/buyer/marketplace" replace />} />
        <Route path="/buyer/marketplace" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerMarketplacePage /></ProtectedRoute>} />
        <Route path="/buyer/optimizer" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerOptimizerPage /></ProtectedRoute>} />
        <Route path="/buyer/orders" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerOrdersPage /></ProtectedRoute>} />
        <Route path="/buyer/trades" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerTradesPage /></ProtectedRoute>} />
        <Route path="/buyer/usage" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerUsagePage /></ProtectedRoute>} />
        <Route path="/buyer/transactions" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerTransactionsPage /></ProtectedRoute>} />
        <Route path="/buyer/wallet" element={<ProtectedRoute allowedRoles={["BUYER"]}><WalletPage /></ProtectedRoute>} />
        <Route path="/buyer/profile" element={<ProtectedRoute allowedRoles={["BUYER"]}><BuyerProfilePage /></ProtectedRoute>} />

        {/* OPERATOR — /operator/* */}
        <Route path="/operator" element={<Navigate to="/operator/operations" replace />} />
        <Route path="/operator/operations" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorOperationsPage /></ProtectedRoute>} />
        <Route path="/operator/grid-nodes" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorGridNodesPage /></ProtectedRoute>} />
        <Route path="/operator/telemetry" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorTelemetryPage /></ProtectedRoute>} />
        <Route path="/operator/energy-flow" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorEnergyFlowPage /></ProtectedRoute>} />
        <Route path="/operator/trades" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorTradesPage /></ProtectedRoute>} />
        <Route path="/operator/settlements" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorSettlementsPage /></ProtectedRoute>} />
        <Route path="/operator/alerts" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorAlertsPage /></ProtectedRoute>} />
        <Route path="/operator/system-status" element={<ProtectedRoute allowedRoles={["OPERATOR"]}><OperatorSystemStatusPage /></ProtectedRoute>} />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>

      <Toaster
        position="top-right"
        theme={theme}
        richColors
        toastOptions={{
          style: { fontFamily: "inherit" },
        }}
      />
    </>
  );
}
