import { useMemo } from "react";
import { Gauge, TrendingUp, Zap } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { EnergyAreaChart } from "@/components/charts/EnergyAreaChart";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { StatCard } from "@/components/dashboard/StatCard";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { telemetryService } from "@/services/telemetry";
import { formatEnergy, formatDateTime } from "@/utils/format";

export default function BuyerUsagePage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const historyQuery = useApiQuery(() => telemetryService.history(prosumerId, 0, 50), [prosumerId]);
  const latestQuery = useApiQuery(() => telemetryService.latest(prosumerId), [prosumerId]);

  const readings = useMemo(() => {
    const content = historyQuery.data?.content ?? [];
    return [...content].sort((a, b) => new Date(a.recordedAt).getTime() - new Date(b.recordedAt).getTime());
  }, [historyQuery.data]);

  const chartData = useMemo(
    () =>
      readings.map((r) => ({
        label: formatDateTime(r.recordedAt).split(",")[0],
        generated: r.energyGenerated,
        consumed: r.energyConsumed,
      })),
    [readings]
  );

  const avgConsumption = readings.length > 0 ? readings.reduce((sum, r) => sum + r.energyConsumed, 0) / readings.length : null;
  const totalConsumption = readings.reduce((sum, r) => sum + r.energyConsumed, 0);

  const loading = historyQuery.loading || latestQuery.loading;
  const error = historyQuery.error || latestQuery.error;

  return (
    <RoleShell title="Energy Usage">
      {loading ? (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : error ? (
        <ErrorState message={error} onRetry={() => { historyQuery.refetch(); latestQuery.refetch(); }} />
      ) : readings.length === 0 ? (
        <Card>
          <EmptyState
            icon={Gauge}
            title="No usage data yet"
            description="Usage readings will appear here once recorded for your account."
          />
        </Card>
      ) : (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <StatCard
              label="Current consumption"
              value={latestQuery.data ? formatEnergy(latestQuery.data.energyConsumed) : "—"}
              icon={Gauge}
              accent="amber"
              index={0}
            />
            <StatCard
              label="Average consumption"
              value={avgConsumption !== null ? formatEnergy(avgConsumption) : "—"}
              icon={TrendingUp}
              accent="cyan"
              index={1}
            />
            <StatCard
              label="Total consumption"
              value={formatEnergy(totalConsumption)}
              icon={Zap}
              accent="emerald"
              index={2}
            />
          </div>

          <Card className="mt-6">
            <CardHeader>
              <div>
                <CardTitle>Consumption over time</CardTitle>
                <CardDescription>Generation is shown alongside for context.</CardDescription>
              </div>
            </CardHeader>
            <CardContent>
              <EnergyAreaChart data={chartData} />
            </CardContent>
          </Card>
        </>
      )}
    </RoleShell>
  );
}
