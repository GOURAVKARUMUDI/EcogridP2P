import { motion } from "framer-motion";
import {
  Users,
  UserCheck,
  Network,
  Sun,
  ArrowLeftRight,
  Store,
  AlertTriangle,
  ShieldCheck,
  HeartPulse,
  CheckCircle2,
  LogIn,
  LogOut as LogOutIcon,
  UserPlus,
  UserMinus,
  UserCog,
  Trash2,
} from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { StatCard } from "@/components/dashboard/StatCard";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { settlementService } from "@/services/settlement";
import { adminService } from "@/services/admin";
import { formatEnergy, formatCurrency, formatDateTime } from "@/utils/format";
import type { AuditEventType } from "@/types";

function isToday(iso: string): boolean {
  const d = new Date(iso);
  const now = new Date();
  return d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate();
}

const EVENT_META: Record<AuditEventType, { label: string; icon: typeof LogIn }> = {
  LOGIN_SUCCESS: { label: "signed in", icon: LogIn },
  LOGIN_FAILURE: { label: "failed to sign in", icon: LogOutIcon },
  REGISTER: { label: "registered an account", icon: UserPlus },
  USER_ACTIVATED: { label: "was activated", icon: UserCheck },
  USER_DEACTIVATED: { label: "was deactivated", icon: UserMinus },
  USER_CREATED_BY_ADMIN: { label: "was created by an admin", icon: UserPlus },
  USER_DELETED_BY_ADMIN: { label: "was deleted by an admin", icon: Trash2 },
  USER_UPDATED: { label: "updated their profile", icon: UserCog },
};

async function fetchOverview() {
  const [prosumersPage, readingsPage, listings, trades, settlementsPage, auditPage, health] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
    matchingService.listings(),
    matchingService.trades(),
    settlementService.list(0, 100),
    prosumerService.auditLogs(0, 50),
    adminService.serviceHealth(),
  ]);
  return { prosumersPage, readingsPage, listings, trades, settlementsPage, auditPage, health };
}

export default function AdminOverviewPage() {
  const { data, loading, error, refetch } = useApiQuery(fetchOverview, []);

  return (
    <RoleShell title="Overview">
      <div className="space-y-6">
        {loading && (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
            {Array.from({ length: 8 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        )}

        {!loading && error && <ErrorState message={error} onRetry={refetch} />}

        {!loading && !error && data && (
          <OverviewContent data={data} />
        )}
      </div>
    </RoleShell>
  );
}

function OverviewContent({ data }: { data: Awaited<ReturnType<typeof fetchOverview>> }) {
  const { prosumersPage, readingsPage, listings, trades, settlementsPage, auditPage, health } = data;

  const activeProsumers = prosumersPage.content.filter((p) => p.role === "PROSUMER" && p.status === "ACTIVE").length;

  const onlineNodes = (() => {
    const ONLINE_THRESHOLD_MS = 5 * 60 * 1000;
    let count = 0;
    const latestByProsumer = new Map<string | number, string>();
    for (const r of readingsPage.content) {
      const existing = latestByProsumer.get(r.prosumerId);
      if (!existing || new Date(r.recordedAt).getTime() > new Date(existing).getTime()) {
        latestByProsumer.set(r.prosumerId, r.recordedAt);
      }
    }
    for (const p of prosumersPage.content) {
      const last = latestByProsumer.get(p.prosumerId);
      if (last && Date.now() - new Date(last).getTime() <= ONLINE_THRESHOLD_MS) count += 1;
    }
    return count;
  })();

  const energyGeneratedToday = readingsPage.content
    .filter((r) => isToday(r.recordedAt))
    .reduce((sum, r) => sum + r.energyGenerated, 0);

  const activeListings = listings.filter((l) => l.status === "ACTIVE").length;

  const energyTradedTodayValue = trades
    .filter((t) => isToday(t.updatedAt))
    .reduce((sum, t) => sum + t.energyAmount * t.clearingPrice, 0);

  const pendingFailedSettlements = settlementsPage.content.filter(
    (s) => s.settlementStatus === "PENDING" || s.settlementStatus === "PROCESSING" || s.settlementStatus === "FAILED"
  ).length;

  const authActivityToday = auditPage.content.filter(
    (a) => a.eventType === "LOGIN_SUCCESS" && isToday(a.createdAt)
  ).length;

  const recentActivity = [...auditPage.content]
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    .slice(0, 6);

  const downServices = health.services.filter((s) => s.status === "DOWN");

  return (
    <>
      <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
        <StatCard label="Total users" value={String(prosumersPage.totalElements)} icon={Users} accent="cyan" index={0} />
        <StatCard label="Active prosumers" value={String(activeProsumers)} icon={UserCheck} accent="emerald" index={1} />
        <StatCard label="Active grid nodes" value={String(onlineNodes)} icon={Network} accent="emerald" index={2} />
        <StatCard label="Energy generated today" value={formatEnergy(energyGeneratedToday)} icon={Sun} accent="amber" index={3} />
        <StatCard label="Energy traded today" value={formatCurrency(energyTradedTodayValue)} icon={ArrowLeftRight} accent="cyan" index={4} />
        <StatCard label="Active listings" value={String(activeListings)} icon={Store} accent="emerald" index={5} />
        <StatCard label="Pending / failed settlements" value={String(pendingFailedSettlements)} icon={AlertTriangle} accent="amber" index={6} />
        <StatCard label="Auth activity today" value={String(authActivityToday)} icon={ShieldCheck} accent="cyan" index={7} />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.1 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Recent activity</CardTitle>
                <CardDescription>Latest events from the platform audit trail</CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              {recentActivity.length === 0 ? (
                <EmptyState icon={ShieldCheck} title="No recent activity" />
              ) : (
                <ul className="space-y-3">
                  {recentActivity.map((log) => {
                    const meta = EVENT_META[log.eventType];
                    const Icon = meta?.icon ?? ShieldCheck;
                    return (
                      <li key={log.auditId} className="flex items-start gap-3 border-b border-graphite-100 pb-3 last:border-0 last:pb-0 dark:border-graphite-800">
                        <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-graphite-100 text-graphite-500 dark:bg-graphite-800 dark:text-graphite-400">
                          <Icon className="h-4 w-4" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <p className="truncate text-sm text-graphite-800 dark:text-graphite-200">
                            <span className="font-medium">{log.actorEmail ?? "Unknown actor"}</span>{" "}
                            {meta?.label ?? log.eventType.toLowerCase().replace(/_/g, " ")}
                          </p>
                          <p className="mt-0.5 text-xs text-graphite-400">{formatDateTime(log.createdAt)}</p>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </CardContent>
          </Card>
        </motion.div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.15 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Service health</CardTitle>
                <CardDescription>Live Gateway probe of every registered service instance</CardDescription>
              </div>
              <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-cyan-50 text-cyan-600 dark:bg-cyan-500/10 dark:text-cyan-400">
                <HeartPulse className="h-4 w-4" />
              </div>
            </CardHeader>
            <CardContent>
              <div className="mb-4 flex items-center gap-6">
                <div>
                  <p className="text-2xl font-bold text-graphite-900 dark:text-white">{health.upCount}</p>
                  <p className="text-xs text-graphite-500 dark:text-graphite-400">Up</p>
                </div>
                <div>
                  <p className="text-2xl font-bold text-graphite-900 dark:text-white">{health.downCount}</p>
                  <p className="text-xs text-graphite-500 dark:text-graphite-400">Down</p>
                </div>
                <div className="ml-auto text-right">
                  <p className="text-xs text-graphite-400">Checked at</p>
                  <p className="text-xs font-medium text-graphite-600 dark:text-graphite-300">{formatDateTime(health.checkedAt)}</p>
                </div>
              </div>

              {downServices.length === 0 ? (
                <div className="flex items-center gap-2 rounded-lg border border-emerald-500/20 bg-emerald-500/5 px-3 py-2.5 text-sm text-emerald-700 dark:text-emerald-400">
                  <CheckCircle2 className="h-4 w-4" />
                  All services healthy
                </div>
              ) : (
                <div className="space-y-2">
                  {downServices.map((s) => (
                    <div
                      key={`${s.serviceName}-${s.instanceId}`}
                      className="flex items-center gap-2 rounded-lg border border-rose-500/20 bg-rose-500/5 px-3 py-2 text-xs text-rose-600 dark:text-rose-400"
                    >
                      <AlertTriangle className="h-3.5 w-3.5 shrink-0" />
                      <span className="font-medium">{s.serviceName}</span>
                      <span className="truncate text-rose-500/80 dark:text-rose-400/80">{s.instanceId}</span>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>
    </>
  );
}
