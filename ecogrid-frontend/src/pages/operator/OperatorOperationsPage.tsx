import { useMemo } from "react";
import { Link } from "react-router-dom";
import { motion } from "framer-motion";
import {
  Radar,
  Network,
  WifiOff,
  Zap,
  Gauge,
  Scale,
  ArrowLeftRight,
  ShieldCheck,
  AlertTriangle,
  ArrowRight,
} from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { StatCard } from "@/components/dashboard/StatCard";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { GridNodeStatusBadge } from "@/components/ui/StatusBadge";
import { Button } from "@/components/ui/Button";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { settlementService } from "@/services/settlement";
import { buildGridNodeSummaries, latestByProsumer } from "@/utils/gridNodes";
import { formatEnergy } from "@/utils/format";

const POLL_INTERVAL_MS = 15000;

async function fetchOperations() {
  const [prosumersPage, readingsPage, transferTrades, settlementsPage] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
    matchingService.trades({ status: "TRANSFER" }),
    settlementService.list(0, 100),
  ]);
  const nodes = buildGridNodeSummaries(prosumersPage.content, latestByProsumer(readingsPage.content));
  return { nodes, transferTrades, settlementsPage };
}

export default function OperatorOperationsPage() {
  const { data, loading, error, refetch } = useApiQuery(fetchOperations, []);

  useInterval(() => refetch(), POLL_INTERVAL_MS);

  const stats = useMemo(() => {
    if (!data) return null;
    const { nodes, transferTrades, settlementsPage } = data;

    const online = nodes.filter((n) => n.status === "ONLINE").length;
    const offline = nodes.filter((n) => n.status === "OFFLINE").length;
    const warning = nodes.filter((n) => n.status === "WARNING").length;

    const generation = nodes.reduce((sum, n) => sum + (n.lastGenerated ?? 0), 0);
    const demand = nodes.reduce((sum, n) => sum + (n.lastConsumed ?? 0), 0);
    const imbalance = generation - demand;

    const pendingFailedSettlements = settlementsPage.content.filter(
      (s) => s.settlementStatus === "PENDING" || s.settlementStatus === "PROCESSING" || s.settlementStatus === "FAILED"
    ).length;

    const imbalanceAlert = demand > 0 && Math.abs(imbalance) > demand * 0.2;
    const alerts = offline + warning + pendingFailedSettlements + (imbalanceAlert ? 1 : 0);

    return { nodes, online, offline, generation, demand, imbalance, activeTransfers: transferTrades.length, pendingFailedSettlements, alerts };
  }, [data]);

  return (
    <RoleShell title="Operations">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-semibold text-white">
              <Radar className="h-5 w-5 text-cyan-400" />
              Live grid operations
            </h2>
            <p className="text-sm text-graphite-400">Platform-wide snapshot, refreshed every 15s</p>
          </div>
          <div className="flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 py-1 text-xs font-medium text-cyan-300">
            <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
            Live
          </div>
        </div>

        {loading && (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
            {Array.from({ length: 7 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        )}

        {!loading && error && <ErrorState message={error} onRetry={refetch} />}

        {!loading && !error && stats && (
          <>
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
              <StatCard label="Grid nodes online" value={String(stats.online)} icon={Network} accent="emerald" index={0} />
              <StatCard label="Grid nodes offline" value={String(stats.offline)} icon={WifiOff} accent="amber" index={1} />
              <StatCard label="Current generation" value={formatEnergy(stats.generation)} icon={Zap} accent="cyan" index={2} />
              <StatCard label="Current demand" value={formatEnergy(stats.demand)} icon={Gauge} accent="cyan" index={3} />
              <StatCard
                label="Grid imbalance"
                value={formatEnergy(stats.imbalance)}
                icon={Scale}
                accent={stats.imbalance >= 0 ? "emerald" : "amber"}
                trend={{ value: stats.imbalance >= 0 ? "Surplus" : "Deficit", positive: stats.imbalance >= 0 }}
                index={4}
              />
              <StatCard label="Active transfers" value={String(stats.activeTransfers)} icon={ArrowLeftRight} accent="cyan" index={5} />
              <StatCard label="Pending settlements" value={String(stats.pendingFailedSettlements)} icon={ShieldCheck} accent="amber" index={6} />
            </div>

            <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.15 }}>
              <Card>
                <CardHeader>
                  <div>
                    <CardTitle>Grid node status</CardTitle>
                    <CardDescription>{stats.nodes.length} nodes derived from live telemetry</CardDescription>
                  </div>
                  {stats.alerts > 0 && (
                    <Button asChild variant="outline" size="sm">
                      <Link to="/operator/alerts">
                        <AlertTriangle className="h-3.5 w-3.5 text-amber-400" />
                        {stats.alerts} active {stats.alerts === 1 ? "alert" : "alerts"}
                        <ArrowRight className="h-3.5 w-3.5" />
                      </Link>
                    </Button>
                  )}
                </CardHeader>
                <CardContent>
                  {stats.nodes.length === 0 ? (
                    <p className="text-sm text-graphite-400">No grid nodes registered yet.</p>
                  ) : (
                    <div className="flex flex-wrap gap-2">
                      {stats.nodes.map((node) => (
                        <div
                          key={node.gridNodeId}
                          className="flex items-center gap-2 rounded-lg border border-graphite-800 bg-graphite-900/60 px-3 py-1.5"
                        >
                          <span className="font-mono text-xs text-graphite-300">{node.gridNodeId}</span>
                          <GridNodeStatusBadge status={node.status} />
                        </div>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>
            </motion.div>
          </>
        )}
      </div>
    </RoleShell>
  );
}
