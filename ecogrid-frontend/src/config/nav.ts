import type { LucideIcon } from "lucide-react";
import {
  LayoutDashboard,
  Users,
  Network,
  Store,
  ArrowLeftRight,
  ShieldCheck,
  Activity,
  HeartPulse,
  Lock,
  Settings,
  Zap,
  Send,
  ListChecks,
  Handshake,
  MapPin,
  UserCircle,
  ShoppingCart,
  ClipboardList,
  Gauge,
  Receipt,
  Radar,
  RadioTower,
  Workflow,
  AlertTriangle,
  MonitorCheck,
  Wallet,
  Sparkles,
} from "lucide-react";
import type { Role } from "@/types";

export interface NavItem {
  to: string;
  label: string;
  icon: LucideIcon;
  end?: boolean;
}

/** Admin Console — enterprise control-center nav (docs/role-based-access.md). */
export const ADMIN_NAV: NavItem[] = [
  { to: "/admin/overview", label: "Overview", icon: LayoutDashboard },
  { to: "/admin/users", label: "Users", icon: Users },
  { to: "/admin/grid-nodes", label: "Grid Nodes", icon: Network },
  { to: "/admin/listings", label: "Energy Listings", icon: Store },
  { to: "/admin/trades", label: "Trades", icon: ArrowLeftRight },
  { to: "/admin/settlements", label: "Settlements", icon: ShieldCheck },
  { to: "/admin/telemetry", label: "Telemetry", icon: Activity },
  { to: "/admin/service-health", label: "Service Health", icon: HeartPulse },
  { to: "/admin/security", label: "Security", icon: Lock },
  { to: "/admin/system-config", label: "System Configuration", icon: Settings },
];

/** Prosumer — personal energy management platform nav. */
export const PROSUMER_NAV: NavItem[] = [
  { to: "/prosumer/dashboard", label: "My Dashboard", icon: LayoutDashboard },
  { to: "/prosumer/energy", label: "My Energy", icon: Zap },
  { to: "/prosumer/telemetry", label: "Telemetry", icon: RadioTower },
  { to: "/prosumer/sell", label: "Sell Energy", icon: Send },
  { to: "/prosumer/optimizer", label: "Smart Optimizer", icon: Sparkles },
  { to: "/prosumer/listings", label: "My Listings", icon: ListChecks },
  { to: "/prosumer/trades", label: "My Trades", icon: Handshake },
  { to: "/prosumer/settlements", label: "Settlements", icon: ShieldCheck },
  { to: "/prosumer/wallet", label: "Wallet", icon: Wallet },
  { to: "/prosumer/grid-node", label: "My Grid Node", icon: MapPin },
  { to: "/prosumer/profile", label: "Profile", icon: UserCircle },
];

/** Buyer — energy marketplace nav. */
export const BUYER_NAV: NavItem[] = [
  { to: "/buyer/marketplace", label: "Marketplace", icon: Store },
  { to: "/buyer/optimizer", label: "Smart Optimizer", icon: Sparkles },
  { to: "/buyer/orders", label: "My Orders", icon: ClipboardList },
  { to: "/buyer/trades", label: "Active Trades", icon: ShoppingCart },
  { to: "/buyer/usage", label: "Energy Usage", icon: Gauge },
  { to: "/buyer/transactions", label: "Transactions", icon: Receipt },
  { to: "/buyer/wallet", label: "Wallet", icon: Wallet },
  { to: "/buyer/profile", label: "Profile", icon: UserCircle },
];

/** Operator — live grid control-room nav. */
export const OPERATOR_NAV: NavItem[] = [
  { to: "/operator/operations", label: "Operations", icon: Radar },
  { to: "/operator/grid-nodes", label: "Grid Nodes", icon: Network },
  { to: "/operator/telemetry", label: "Live Telemetry", icon: RadioTower },
  { to: "/operator/energy-flow", label: "Energy Flow", icon: Workflow },
  { to: "/operator/trades", label: "Trades", icon: ArrowLeftRight },
  { to: "/operator/settlements", label: "Settlements", icon: ShieldCheck },
  { to: "/operator/alerts", label: "Alerts", icon: AlertTriangle },
  { to: "/operator/system-status", label: "System Status", icon: MonitorCheck },
];

export const NAV_BY_ROLE: Record<Role, NavItem[]> = {
  ADMIN: ADMIN_NAV,
  PROSUMER: PROSUMER_NAV,
  BUYER: BUYER_NAV,
  OPERATOR: OPERATOR_NAV,
};
