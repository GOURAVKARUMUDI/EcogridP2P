import { useMemo, useState, type FormEvent } from "react";
import { motion } from "framer-motion";
import { Activity, Zap, Gauge, TrendingUp, Send, RadioTower } from "lucide-react";
import { toast } from "sonner";
import { StatCard } from "@/components/dashboard/StatCard";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { EnergyAreaChart } from "@/components/charts/EnergyAreaChart";
import { Skeleton, SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { telemetryService } from "@/services/telemetry";
import { formatEnergy, formatDateTime, formatTime } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";

const POLL_INTERVAL_MS = 20000;

export default function ProsumerTelemetryPage() {
  const { prosumer } = useAuth();
  const prosumerId = prosumer?.prosumerId ?? 0;

  const historyQuery = useApiQuery(() => telemetryService.history(prosumerId, 0, 50), [prosumerId]);
  const latestQuery = useApiQuery(() => telemetryService.latest(prosumerId), [prosumerId]);

  useInterval(() => {
    historyQuery.refetch();
    latestQuery.refetch();
  }, POLL_INTERVAL_MS);

  const [generated, setGenerated] = useState("");
  const [consumed, setConsumed] = useState("");
  const [errors, setErrors] = useState<{ generated?: string; consumed?: string; form?: string }>({});
  const [submitting, setSubmitting] = useState(false);

  const readings = useMemo(() => [...(historyQuery.data?.content ?? [])].reverse(), [historyQuery.data]);
  const latest = latestQuery.data;

  const totalGenerated = readings.reduce((sum, r) => sum + r.energyGenerated, 0);
  const totalConsumed = readings.reduce((sum, r) => sum + r.energyConsumed, 0);
  const avgSurplus = readings.length ? readings.reduce((sum, r) => sum + r.netSurplus, 0) / readings.length : 0;

  const chartData = readings.map((r) => ({ label: formatTime(r.recordedAt), generated: r.energyGenerated, consumed: r.energyConsumed }));

  const historyRows = useMemo(
    () => [...readings].reverse().slice(0, 15),
    [readings]
  );

  function validate(): boolean {
    const next: typeof errors = {};
    const g = Number(generated);
    const c = Number(consumed);
    if (!generated || Number.isNaN(g) || g < 0) next.generated = "Enter a valid non-negative reading";
    if (!consumed || Number.isNaN(c) || c < 0) next.consumed = "Enter a valid non-negative reading";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!validate()) return;
    setSubmitting(true);
    try {
      await telemetryService.submit({ prosumerId, energyGenerated: Number(generated), energyConsumed: Number(consumed) });
      toast.success("Meter reading recorded");
      setGenerated("");
      setConsumed("");
      setErrors({});
      historyQuery.refetch();
      latestQuery.refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Failed to submit reading" });
    } finally {
      setSubmitting(false);
    }
  }

  const loading = historyQuery.loading || latestQuery.loading;
  const error = historyQuery.error || latestQuery.error;

  return (
    <RoleShell title="Telemetry">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Meter telemetry</h2>
            <p className="text-sm text-graphite-500 dark:text-graphite-400">Submit readings and track your recent history</p>
          </div>
          <div className="flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-medium text-emerald-700 dark:border-emerald-500/20 dark:bg-emerald-500/10 dark:text-emerald-400">
            <RadioTower className="h-3.5 w-3.5" />
            Polling active
          </div>
        </div>

        {error && !loading ? (
          <ErrorState
            message={error}
            onRetry={() => {
              historyQuery.refetch();
              latestQuery.refetch();
            }}
          />
        ) : (
          <>
            <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
              <Card className="lg:col-span-2">
                <CardHeader>
                  <div>
                    <CardTitle>Generation vs consumption</CardTitle>
                    <CardDescription>Last {readings.length} readings</CardDescription>
                  </div>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <Skeleton className="h-[280px] w-full" />
                  ) : chartData.length === 0 ? (
                    <EmptyState icon={Gauge} title="No readings yet" description="Submit your first meter reading to see the trend." />
                  ) : (
                    <EnergyAreaChart data={chartData} />
                  )}
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <CardTitle>Submit a reading</CardTitle>
                </CardHeader>
                <CardContent>
                  <form onSubmit={handleSubmit} className="space-y-4">
                    <div>
                      <Label htmlFor="generated">Energy generated (kWh)</Label>
                      <Input
                        id="generated"
                        type="number"
                        step="0.01"
                        min="0"
                        value={generated}
                        onChange={(e) => setGenerated(e.target.value)}
                        error={errors.generated}
                        placeholder="e.g. 12.5"
                      />
                      <FieldError>{errors.generated}</FieldError>
                    </div>
                    <div>
                      <Label htmlFor="consumed">Energy consumed (kWh)</Label>
                      <Input
                        id="consumed"
                        type="number"
                        step="0.01"
                        min="0"
                        value={consumed}
                        onChange={(e) => setConsumed(e.target.value)}
                        error={errors.consumed}
                        placeholder="e.g. 8.2"
                      />
                      <FieldError>{errors.consumed}</FieldError>
                    </div>
                    <FieldError>{errors.form}</FieldError>
                    <Button type="submit" className="w-full" loading={submitting}>
                      <Send className="h-4 w-4" />
                      Submit reading
                    </Button>
                  </form>
                </CardContent>
              </Card>
            </div>

            <div>
              <h3 className="mb-3 text-sm font-semibold text-graphite-900 dark:text-graphite-100">Latest meter reading</h3>
              {loading ? (
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <SkeletonCard key={i} />
                  ))}
                </div>
              ) : !latest ? (
                <Card>
                  <EmptyState icon={Activity} title="No readings yet" description="Your latest reading will appear here once submitted." />
                </Card>
              ) : (
                <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
                  <StatCard label="Generated" value={formatEnergy(latest.energyGenerated)} icon={Zap} accent="amber" index={0} />
                  <StatCard label="Consumed" value={formatEnergy(latest.energyConsumed)} icon={Gauge} accent="cyan" index={1} />
                  <StatCard label="Net surplus" value={formatEnergy(latest.netSurplus)} icon={TrendingUp} accent="emerald" index={2} />
                  <StatCard label="30-reading avg surplus" value={formatEnergy(avgSurplus)} icon={Activity} accent="graphite" index={3} />
                </div>
              )}
            </div>

            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Reading history</CardTitle>
                  <CardDescription>
                    {readings.length} readings · {formatEnergy(totalGenerated)} generated, {formatEnergy(totalConsumed)} consumed over this period
                  </CardDescription>
                </div>
              </CardHeader>
              <CardContent className="p-0">
                {loading ? (
                  <div className="space-y-3 p-5">
                    {Array.from({ length: 5 }).map((_, i) => (
                      <Skeleton key={i} className="h-10 w-full" />
                    ))}
                  </div>
                ) : historyRows.length === 0 ? (
                  <EmptyState icon={Gauge} title="No history yet" description="Submitted readings will be listed here, newest first." />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                          <th className="px-5 py-3 font-medium">Timestamp</th>
                          <th className="px-5 py-3 font-medium">Generated</th>
                          <th className="px-5 py-3 font-medium">Consumed</th>
                          <th className="px-5 py-3 font-medium">Net surplus</th>
                        </tr>
                      </thead>
                      <tbody>
                        {historyRows.map((r) => (
                          <motion.tr
                            key={r.readingId}
                            initial={{ opacity: 0 }}
                            animate={{ opacity: 1 }}
                            className="border-b border-graphite-50 last:border-0 dark:border-graphite-800/60"
                          >
                            <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatDateTime(r.recordedAt)}</td>
                            <td className="px-5 py-3 font-medium text-graphite-900 dark:text-graphite-100">{formatEnergy(r.energyGenerated)}</td>
                            <td className="px-5 py-3 text-graphite-600 dark:text-graphite-300">{formatEnergy(r.energyConsumed)}</td>
                            <td className={r.netSurplus >= 0 ? "px-5 py-3 font-medium text-emerald-600 dark:text-emerald-400" : "px-5 py-3 font-medium text-rose-500"}>
                              {formatEnergy(r.netSurplus)}
                            </td>
                          </motion.tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </CardContent>
            </Card>
          </>
        )}
      </div>
    </RoleShell>
  );
}
