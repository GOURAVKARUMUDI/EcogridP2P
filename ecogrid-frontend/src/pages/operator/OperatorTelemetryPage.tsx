import { useState } from "react";
import { motion } from "framer-motion";
import { RadioTower, Activity, ChevronLeft, ChevronRight } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { telemetryService } from "@/services/telemetry";
import { formatEnergy, formatDateTime } from "@/utils/format";

const POLL_INTERVAL_MS = 10000;
const PAGE_SIZE = 50;

export default function OperatorTelemetryPage() {
  const [page, setPage] = useState(0);
  const { data, loading, error, refetch } = useApiQuery(() => telemetryService.allReadings(page, PAGE_SIZE), [page]);

  useInterval(() => refetch(), POLL_INTERVAL_MS);

  const readings = data?.content ?? [];

  return (
    <RoleShell title="Live Telemetry">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-semibold text-white">
              <RadioTower className="h-5 w-5 text-cyan-400" />
              Platform-wide telemetry feed
            </h2>
            <p className="text-sm text-graphite-400">Every meter reading submitted across the grid</p>
          </div>
          <div className="flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 py-1 text-xs font-medium text-cyan-300">
            <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
            Polling active
          </div>
        </div>

        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Readings</CardTitle>
                <CardDescription>
                  {data ? `${data.totalElements} total readings · page ${data.number + 1} of ${Math.max(data.totalPages, 1)}` : "Loading…"}
                </CardDescription>
              </div>
            </CardHeader>
            <CardContent className="p-0">
              {loading && (
                <div className="p-2">
                  {Array.from({ length: 8 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && readings.length === 0 && (
                <EmptyState icon={Activity} title="No telemetry yet" description="Readings will stream in here as prosumers submit them." />
              )}

              {!loading && !error && readings.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-800 text-xs uppercase tracking-wide text-graphite-500">
                        <th className="px-5 py-3 font-medium">Prosumer ID</th>
                        <th className="px-5 py-3 font-medium">Generated</th>
                        <th className="px-5 py-3 font-medium">Consumed</th>
                        <th className="px-5 py-3 font-medium">Net surplus</th>
                        <th className="px-5 py-3 font-medium">Recorded at</th>
                      </tr>
                    </thead>
                    <tbody>
                      {readings.map((r) => (
                        <motion.tr key={r.readingId} initial={{ opacity: 0 }} animate={{ opacity: 1 }} className="border-b border-graphite-800/60 last:border-0">
                          <td className="px-5 py-3 font-mono text-graphite-200">#{r.prosumerId}</td>
                          <td className="px-5 py-3 font-mono text-graphite-200">{formatEnergy(r.energyGenerated)}</td>
                          <td className="px-5 py-3 font-mono text-graphite-200">{formatEnergy(r.energyConsumed)}</td>
                          <td className={`px-5 py-3 font-mono font-medium ${r.netSurplus >= 0 ? "text-emerald-400" : "text-rose-400"}`}>
                            {formatEnergy(r.netSurplus)}
                          </td>
                          <td className="px-5 py-3 text-graphite-400">{formatDateTime(r.recordedAt)}</td>
                        </motion.tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>
        </motion.div>

        {data && data.totalPages > 1 && (
          <div className="flex items-center justify-between">
            <p className="text-xs text-graphite-500">
              Showing {readings.length} of {data.totalElements} readings
            </p>
            <div className="flex items-center gap-2">
              <Button variant="outline" size="sm" onClick={() => setPage((p) => Math.max(0, p - 1))} disabled={page === 0}>
                <ChevronLeft className="h-3.5 w-3.5" />
                Previous
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setPage((p) => Math.min((data.totalPages ?? 1) - 1, p + 1))}
                disabled={page >= data.totalPages - 1}
              >
                Next
                <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        )}
      </div>
    </RoleShell>
  );
}
