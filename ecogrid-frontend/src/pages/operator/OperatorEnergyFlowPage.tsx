import { useMemo } from "react";
import { motion } from "framer-motion";
import { Workflow, Sun, Gauge, TrendingUp, ArrowLeftRight } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { StatCard } from "@/components/dashboard/StatCard";
import { Skeleton } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EnergyFlowDiagram } from "@/components/energy/EnergyFlowDiagram";
import { useApiQuery } from "@/hooks/useApiQuery";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { buildGridNodeSummaries, latestByProsumer } from "@/utils/gridNodes";
import { formatEnergy } from "@/utils/format";

async function fetchEnergyFlow() {
  const [prosumersPage, readingsPage, settledTrades] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
    matchingService.trades({ status: "SETTLED" }),
  ]);
  const nodes = buildGridNodeSummaries(prosumersPage.content, latestByProsumer(readingsPage.content));
  return { nodes, settledTrades };
}

export default function OperatorEnergyFlowPage() {
  const { data, loading, error, refetch } = useApiQuery(fetchEnergyFlow, []);

  const flow = useMemo(() => {
    if (!data) return null;
    const generated = data.nodes.reduce((sum, n) => sum + (n.lastGenerated ?? 0), 0);
    const consumed = data.nodes.reduce((sum, n) => sum + (n.lastConsumed ?? 0), 0);
    const surplus = generated - consumed;
    const traded = data.settledTrades.reduce((sum, t) => sum + t.energyAmount, 0);
    return { generated, consumed, surplus, traded };
  }, [data]);

  return (
    <RoleShell title="Energy Flow">
      <div className="space-y-6">
        <div>
          <h2 className="flex items-center gap-2 text-lg font-semibold text-white">
            <Workflow className="h-5 w-5 text-cyan-400" />
            Platform-wide energy flow
          </h2>
          <p className="text-sm text-graphite-400">Live generation, demand and cleared trade volume across the grid</p>
        </div>

        {loading && (
          <Card>
            <CardContent>
              <Skeleton className="h-40 w-full" />
            </CardContent>
          </Card>
        )}

        {!loading && error && <ErrorState message={error} onRetry={refetch} />}

        {!loading && !error && flow && (
          <>
            <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
              <Card className="border-cyan-500/20 bg-graphite-900/60">
                <CardHeader>
                  <div>
                    <CardTitle>Grid flow diagram</CardTitle>
                    <CardDescription>Solar generation through to buyer delivery, aggregated across all grid nodes</CardDescription>
                  </div>
                </CardHeader>
                <CardContent className="py-8">
                  <EnergyFlowDiagram
                    generated={flow.generated}
                    consumed={flow.consumed}
                    surplus={flow.surplus}
                    traded={flow.traded}
                    personal={false}
                  />
                </CardContent>
              </Card>
            </motion.div>

            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
              <StatCard label="Total generation" value={formatEnergy(flow.generated)} icon={Sun} accent="amber" index={0} />
              <StatCard label="Total demand" value={formatEnergy(flow.consumed)} icon={Gauge} accent="cyan" index={1} />
              <StatCard
                label="Net surplus"
                value={formatEnergy(flow.surplus)}
                icon={TrendingUp}
                accent={flow.surplus >= 0 ? "emerald" : "amber"}
                index={2}
              />
              <StatCard label="Settled trade volume" value={formatEnergy(flow.traded)} icon={ArrowLeftRight} accent="cyan" index={3} />
            </div>
          </>
        )}
      </div>
    </RoleShell>
  );
}
