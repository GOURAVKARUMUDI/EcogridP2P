import { useMemo } from "react";
import { motion } from "framer-motion";
import { AlertTriangle, WifiOff, RadioTower, ShieldAlert, Scale, ShieldCheck } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Badge } from "@/components/ui/Badge";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { settlementService } from "@/services/settlement";
import { buildGridNodeSummaries, latestByProsumer } from "@/utils/gridNodes";
import { formatDateTime, formatEnergy } from "@/utils/format";

const POLL_INTERVAL_MS = 15000;

type Severity = "critical" | "warning";

interface Alert {
  id: string;
  severity: Severity;
  icon: typeof AlertTriangle;
  title: string;
  description: string;
  timestamp: string | null;
}

const SEVERITY_ORDER: Record<Severity, number> = { critical: 0, warning: 1 };
const SEVERITY_STYLES: Record<Severity, { badge: "rose" | "amber"; ring: string; iconBg: string; iconColor: string }> = {
  critical: { badge: "rose", ring: "border-rose-500/20 bg-rose-500/5", iconBg: "bg-rose-500/10", iconColor: "text-rose-400" },
  warning: { badge: "amber", ring: "border-amber-500/20 bg-amber-500/5", iconBg: "bg-amber-500/10", iconColor: "text-amber-400" },
};

async function fetchAlertData() {
  const [prosumersPage, readingsPage, settlementsPage] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
    settlementService.list(0, 100),
  ]);
  const nodes = buildGridNodeSummaries(prosumersPage.content, latestByProsumer(readingsPage.content));
  return { nodes, settlementsPage };
}

export default function OperatorAlertsPage() {
  const { data, loading, error, refetch } = useApiQuery(fetchAlertData, []);

  useInterval(() => refetch(), POLL_INTERVAL_MS);

  const alerts = useMemo<Alert[]>(() => {
    if (!data) return [];
    const { nodes, settlementsPage } = data;
    const list: Alert[] = [];

    for (const node of nodes) {
      if (node.status === "OFFLINE") {
        list.push({
          id: `node-offline-${node.gridNodeId}`,
          severity: "critical",
          icon: WifiOff,
          title: `Grid node ${node.gridNodeId} is offline`,
          description: `No telemetry from ${node.ownerName}'s node in over 30 minutes.`,
          timestamp: node.lastReadingAt,
        });
      } else if (node.status === "WARNING") {
        list.push({
          id: `node-warning-${node.gridNodeId}`,
          severity: "warning",
          icon: RadioTower,
          title: `Grid node ${node.gridNodeId} is delayed`,
          description: `${node.ownerName}'s node hasn't reported in over 5 minutes.`,
          timestamp: node.lastReadingAt,
        });
      }
    }

    for (const s of settlementsPage.content) {
      if (s.settlementStatus === "FAILED") {
        list.push({
          id: `settlement-failed-${s.settlementId}`,
          severity: "critical",
          icon: ShieldAlert,
          title: `Settlement #${s.settlementId} failed`,
          description: `Trade #${s.tradeId} settlement failed and needs a retry.`,
          timestamp: s.completedAt,
        });
      } else if (s.settlementStatus === "PENDING" || s.settlementStatus === "PROCESSING") {
        list.push({
          id: `settlement-pending-${s.settlementId}`,
          severity: "warning",
          icon: ShieldAlert,
          title: `Settlement #${s.settlementId} ${s.settlementStatus === "PROCESSING" ? "syncing" : "pending"}`,
          description: `Trade #${s.tradeId} settlement is ${s.settlementStatus === "PROCESSING" ? "waiting for outbox delivery" : "still pending"}.`,
          timestamp: s.completedAt,
        });
      }
    }

    const generation = nodes.reduce((sum, n) => sum + (n.lastGenerated ?? 0), 0);
    const demand = nodes.reduce((sum, n) => sum + (n.lastConsumed ?? 0), 0);
    const imbalance = generation - demand;
    if (demand > 0 && Math.abs(imbalance) > demand * 0.2) {
      list.push({
        id: "grid-imbalance",
        severity: "warning",
        icon: Scale,
        title: "Grid imbalance exceeds 20% of demand",
        description: `Generation ${formatEnergy(generation)} vs demand ${formatEnergy(demand)} (${imbalance >= 0 ? "surplus" : "deficit"} of ${formatEnergy(Math.abs(imbalance))}).`,
        timestamp: null,
      });
    }

    return list.sort((a, b) => SEVERITY_ORDER[a.severity] - SEVERITY_ORDER[b.severity]);
  }, [data]);

  return (
    <RoleShell title="Alerts">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-semibold text-white">
              <AlertTriangle className="h-5 w-5 text-amber-400" />
              Grid alerts
            </h2>
            <p className="text-sm text-graphite-400">Computed live from telemetry and settlement state — refreshed every 15s</p>
          </div>
          <div className="flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 py-1 text-xs font-medium text-cyan-300">
            <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
            Live
          </div>
        </div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Active alerts</CardTitle>
                <CardDescription>
                  There is no backend alerts table — every alert here is derived live from grid-node status and
                  settlement state, recomputed on each poll.
                </CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              {loading && (
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <SkeletonCard key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && alerts.length === 0 && (
                <EmptyState icon={ShieldCheck} title="No active alerts — grid is nominal" description="All grid nodes are reporting and settlements are clear." />
              )}

              {!loading && !error && alerts.length > 0 && (
                <ul className="space-y-3">
                  {alerts.map((alert, i) => {
                    const style = SEVERITY_STYLES[alert.severity];
                    return (
                      <motion.li
                        key={alert.id}
                        initial={{ opacity: 0, y: 6 }}
                        animate={{ opacity: 1, y: 0 }}
                        transition={{ duration: 0.25, delay: i * 0.03 }}
                        className={`flex items-start gap-3 rounded-lg border px-4 py-3 ${style.ring}`}
                      >
                        <div className={`mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg ${style.iconBg} ${style.iconColor}`}>
                          <alert.icon className="h-4 w-4" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center gap-2">
                            <p className="text-sm font-medium text-graphite-100">{alert.title}</p>
                            <Badge variant={style.badge}>{alert.severity === "critical" ? "Critical" : "Warning"}</Badge>
                          </div>
                          <p className="mt-1 text-xs text-graphite-400">{alert.description}</p>
                          {alert.timestamp && (
                            <p className="mt-1 text-[11px] text-graphite-500">{formatDateTime(alert.timestamp)}</p>
                          )}
                        </div>
                      </motion.li>
                    );
                  })}
                </ul>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>
    </RoleShell>
  );
}
