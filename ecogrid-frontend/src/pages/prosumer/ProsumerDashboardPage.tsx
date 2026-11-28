import { useMemo } from "react";
import { Link } from "react-router-dom";
import { Zap, Gauge, TrendingUp, ArrowLeftRight, IndianRupee, ShieldCheck, Activity, Store } from "lucide-react";
import { StatCard } from "@/components/dashboard/StatCard";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { EnergyAreaChart } from "@/components/charts/EnergyAreaChart";
import { PriceTrendChart } from "@/components/charts/PriceTrendChart";
import { VolumeBarChart } from "@/components/charts/VolumeBarChart";
import { TradeStatusBadge } from "@/components/ui/StatusBadge";
import { EnergyFlowDiagram } from "@/components/energy/EnergyFlowDiagram";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { telemetryService } from "@/services/telemetry";
import { matchingService } from "@/services/matching";
import { formatCurrency, formatEnergy, formatTime } from "@/utils/format";

export default function ProsumerDashboardPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const telemetryQuery = useApiQuery(() => telemetryService.history(prosumerId, 0, 20), [prosumerId]);
  const listingsQuery = useApiQuery(() => matchingService.listings(), []);
  const tradesQuery = useApiQuery(() => matchingService.trades({ mine: true }), []);

  const loading = telemetryQuery.loading || listingsQuery.loading || tradesQuery.loading;
  const error = telemetryQuery.error || listingsQuery.error || tradesQuery.error;

  const readings = useMemo(() => [...(telemetryQuery.data?.content ?? [])].reverse(), [telemetryQuery.data]);
  const listings = listingsQuery.data ?? [];
  const trades = tradesQuery.data ?? [];
  const myListings = listings.filter((l) => l.sellerId === prosumerId);

  const totalGenerated = readings.reduce((sum, r) => sum + r.energyGenerated, 0);
  const totalConsumed = readings.reduce((sum, r) => sum + r.energyConsumed, 0);
  const surplus = totalGenerated - totalConsumed;
  const activeTrades = trades.filter((t) => t.tradeStatus === "MATCHED" || t.tradeStatus === "TRANSFER").length;
  const currentPrice = myListings.length ? Math.min(...myListings.map((l) => l.pricePerUnit)) : 0;
  const settledToday = trades
    .filter((t) => t.tradeStatus === "SETTLED")
    .reduce((sum, t) => sum + t.energyAmount * t.clearingPrice, 0);
  const tradedAsSeller = trades
    .filter((t) => t.tradeStatus === "SETTLED" && t.sellerId === prosumerId)
    .reduce((sum, t) => sum + t.energyAmount, 0);

  const energyChartData = readings.map((r) => ({
    label: formatTime(r.recordedAt),
    generated: r.energyGenerated,
    consumed: r.energyConsumed,
  }));

  const priceChartData = [...myListings]
    .sort((a, b) => new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime())
    .map((l) => ({ label: formatTime(l.createdAt), price: l.pricePerUnit }));

  const volumeChartData = trades.map((t) => ({ label: `#${t.tradeId}`, volume: t.energyAmount })).slice(-8);

  const recentActivity = [
    ...trades.map((t) => ({
      id: `trade-${t.tradeId}`,
      time: t.updatedAt,
      icon: ArrowLeftRight,
      text: `Trade #${t.tradeId} · ${formatEnergy(t.energyAmount)} @ ${formatCurrency(t.clearingPrice)}/kWh`,
      status: t.tradeStatus as string | null,
    })),
    ...readings.slice(-3).map((r) => ({
      id: `reading-${r.readingId}`,
      time: r.recordedAt,
      icon: Gauge,
      text: `Meter reading · ${formatEnergy(r.energyGenerated)} generated`,
      status: null as string | null,
    })),
  ]
    .sort((a, b) => new Date(b.time).getTime() - new Date(a.time).getTime())
    .slice(0, 6);

  return (
    <RoleShell title="My Dashboard">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">
              Welcome back, {prosumer?.name.split(" ")[0]}
            </h2>
            <p className="text-sm text-graphite-500 dark:text-graphite-400">
              Your personal energy snapshot for grid node {prosumer?.gridNodeId}
            </p>
          </div>
        </div>

        {error && !loading ? (
          <ErrorState
            message={error}
            onRetry={() => {
              telemetryQuery.refetch();
              listingsQuery.refetch();
              tradesQuery.refetch();
            }}
          />
        ) : loading ? (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            {Array.from({ length: 8 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        ) : (
          <>
            <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
              <StatCard label="Energy generated" value={formatEnergy(totalGenerated)} icon={Zap} accent="amber" index={0} />
              <StatCard label="Energy consumed" value={formatEnergy(totalConsumed)} icon={Gauge} accent="cyan" index={1} />
              <StatCard label="Available surplus" value={formatEnergy(Math.max(surplus, 0))} icon={TrendingUp} accent="emerald" index={2} />
              <StatCard label="Active trades" value={String(activeTrades)} icon={ArrowLeftRight} accent="graphite" index={3} />
              <StatCard label="Current listing price" value={currentPrice ? formatCurrency(currentPrice) + "/kWh" : "—"} icon={IndianRupee} accent="emerald" index={4} />
              <StatCard label="Settled today" value={formatCurrency(settledToday)} icon={ShieldCheck} accent="emerald" index={5} />
              <StatCard label="Active listings" value={String(myListings.length)} icon={Store} accent="cyan" index={6} />
              <StatCard label="Total trades" value={String(trades.length)} icon={Activity} accent="graphite" index={7} />
            </div>

            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Your energy flow</CardTitle>
                  <CardDescription>Solar generation through to a matched buyer</CardDescription>
                </div>
              </CardHeader>
              <CardContent>
                <EnergyFlowDiagram
                  generated={totalGenerated}
                  consumed={totalConsumed}
                  surplus={Math.max(surplus, 0)}
                  traded={tradedAsSeller}
                  personal
                />
              </CardContent>
            </Card>

            <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
              <Card className="lg:col-span-2">
                <CardHeader>
                  <div>
                    <CardTitle>Generation vs consumption</CardTitle>
                    <CardDescription>Recent meter readings</CardDescription>
                  </div>
                </CardHeader>
                <CardContent>
                  {energyChartData.length === 0 ? (
                    <EmptyState icon={Gauge} title="No telemetry yet" description="Submit a meter reading to see your energy trend." />
                  ) : (
                    <EnergyAreaChart data={energyChartData} />
                  )}
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <CardTitle>Recent activity</CardTitle>
                </CardHeader>
                <CardContent>
                  {recentActivity.length === 0 ? (
                    <EmptyState icon={Activity} title="No activity yet" description="Trades and readings will show up here." />
                  ) : (
                    <ul className="space-y-3">
                      {recentActivity.map((item) => (
                        <li key={item.id} className="flex items-start gap-3">
                          <div className="mt-0.5 flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-graphite-100 text-graphite-500 dark:bg-graphite-800 dark:text-graphite-400">
                            <item.icon className="h-3.5 w-3.5" />
                          </div>
                          <div className="min-w-0 flex-1">
                            <p className="truncate text-xs font-medium text-graphite-800 dark:text-graphite-200">{item.text}</p>
                            <div className="mt-0.5 flex items-center gap-2">
                              <span className="text-[11px] text-graphite-400">{formatTime(item.time)}</span>
                              {item.status && <TradeStatusBadge status={item.status as any} />}
                            </div>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}
                </CardContent>
              </Card>
            </div>

            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              <Card>
                <CardHeader>
                  <div>
                    <CardTitle>Your listing price trend</CardTitle>
                    <CardDescription>Price per kWh across your listings</CardDescription>
                  </div>
                </CardHeader>
                <CardContent>
                  {priceChartData.length === 0 ? (
                    <EmptyState
                      icon={Store}
                      title="No listings yet"
                      description="List your surplus energy to see price trends."
                      action={
                        <Link to="/prosumer/sell" className="text-xs font-medium text-emerald-600 hover:underline dark:text-emerald-400">
                          Sell energy
                        </Link>
                      }
                    />
                  ) : (
                    <PriceTrendChart data={priceChartData} />
                  )}
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <div>
                    <CardTitle>Trade volume</CardTitle>
                    <CardDescription>Energy amount per recent trade</CardDescription>
                  </div>
                </CardHeader>
                <CardContent>
                  {volumeChartData.length === 0 ? (
                    <EmptyState icon={ArrowLeftRight} title="No trades yet" description="Your trades will appear here once matched." />
                  ) : (
                    <VolumeBarChart data={volumeChartData} />
                  )}
                </CardContent>
              </Card>
            </div>
          </>
        )}
      </div>
    </RoleShell>
  );
}
