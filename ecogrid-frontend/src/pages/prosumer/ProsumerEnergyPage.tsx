import { useMemo } from "react";
import { Sun, Gauge, TrendingUp, IndianRupee, Send } from "lucide-react";
import { StatCard } from "@/components/dashboard/StatCard";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { EnergyFlowDiagram } from "@/components/energy/EnergyFlowDiagram";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { formatCurrency, formatEnergy } from "@/utils/format";

export default function ProsumerEnergyPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const historyQuery = useApiQuery(() => telemetryService.history(prosumerId, 0, 50), [prosumerId]);
  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);

  const loading = historyQuery.loading || tradesQuery.loading;
  const error = historyQuery.error || tradesQuery.error;

  const readings = useMemo(() => [...(historyQuery.data?.content ?? [])].reverse(), [historyQuery.data]);
  const trades = tradesQuery.data ?? [];

  const totalGenerated = readings.reduce((sum, r) => sum + r.energyGenerated, 0);
  const totalConsumed = readings.reduce((sum, r) => sum + r.energyConsumed, 0);
  const surplus = Math.max(totalGenerated - totalConsumed, 0);

  const settledAsSeller = trades.filter((t) => t.tradeStatus === "SETTLED" && t.sellerId === prosumerId);
  const energySold = settledAsSeller.reduce((sum, t) => sum + t.energyAmount, 0);
  const estimatedRevenue = settledAsSeller.reduce((sum, t) => sum + t.energyAmount * t.clearingPrice, 0);

  return (
    <RoleShell title="My Energy">
      <div className="space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Your energy flow</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">
            From solar generation to a matched buyer on the EcoGrid marketplace
          </p>
        </div>

        {error && !loading ? (
          <ErrorState
            message={error}
            onRetry={() => {
              historyQuery.refetch();
              tradesQuery.refetch();
            }}
          />
        ) : loading ? (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-5">
            {Array.from({ length: 5 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        ) : (
          <>
            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Solar → Home/Business → Surplus → EcoGrid Market → Buyer</CardTitle>
                  <CardDescription>Live view of where your generated energy goes</CardDescription>
                </div>
              </CardHeader>
              <CardContent>
                <EnergyFlowDiagram generated={totalGenerated} consumed={totalConsumed} surplus={surplus} traded={energySold} personal />
              </CardContent>
            </Card>

            <div className="grid grid-cols-2 gap-4 sm:grid-cols-5">
              <StatCard label="Generation (period)" value={formatEnergy(totalGenerated)} icon={Sun} accent="amber" index={0} />
              <StatCard label="Consumption (period)" value={formatEnergy(totalConsumed)} icon={Gauge} accent="cyan" index={1} />
              <StatCard label="Current surplus" value={formatEnergy(surplus)} icon={TrendingUp} accent="emerald" index={2} />
              <StatCard label="Energy sold (settled)" value={formatEnergy(energySold)} icon={Send} accent="emerald" index={3} />
              <StatCard label="Estimated revenue" value={formatCurrency(estimatedRevenue)} icon={IndianRupee} accent="graphite" index={4} />
            </div>

            <Card>
              <CardHeader>
                <CardTitle>How your energy flows</CardTitle>
              </CardHeader>
              <CardContent>
                <p className="text-sm leading-relaxed text-graphite-600 dark:text-graphite-300">
                  Your solar generation covers home/business load first; the surplus is listed on the EcoGrid
                  marketplace and delivered to a matched buyer once a trade settles. Numbers above reflect your
                  last {readings.length} submitted meter readings and settled trades where you were the seller.
                </p>
              </CardContent>
            </Card>
          </>
        )}
      </div>
    </RoleShell>
  );
}
