import { useState } from "react";
import { motion } from "framer-motion";
import { Activity, ChevronLeft, ChevronRight } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { cn } from "@/utils/cn";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { telemetryService } from "@/services/telemetry";
import { formatDateTime, formatEnergy } from "@/utils/format";

const LIVE_POLL_MS = 20_000;

export default function AdminTelemetryPage() {
  const [page, setPage] = useState(0);
  const { data, loading, error, refetch } = useApiQuery(() => telemetryService.allReadings(page, 50), [page]);

  useInterval(() => {
    if (page === 0) refetch();
  }, LIVE_POLL_MS);

  return (
    <RoleShell title="Telemetry">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Platform telemetry feed</CardTitle>
                <CardDescription>Every energy reading submitted across the grid</CardDescription>
              </div>
              <div className="flex items-center gap-1.5 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-2.5 py-1 text-xs font-medium text-emerald-600 dark:text-emerald-400">
                <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
                Live
              </div>
            </CardHeader>
            <CardContent>
              {loading && (
                <div className="-mx-5">
                  {Array.from({ length: 8 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && data && data.content.length === 0 && (
                <EmptyState icon={Activity} title="No telemetry yet" description="Readings will appear here as grid nodes report." />
              )}

              {!loading && !error && data && data.content.length > 0 && (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                          <th className="pb-3 pr-4 font-medium">Prosumer ID</th>
                          <th className="pb-3 pr-4 font-medium">Generated</th>
                          <th className="pb-3 pr-4 font-medium">Consumed</th>
                          <th className="pb-3 pr-4 font-medium">Net Surplus</th>
                          <th className="pb-3 pr-4 font-medium">Recorded At</th>
                        </tr>
                      </thead>
                      <tbody>
                        {data.content.map((r) => (
                          <tr key={r.readingId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                            <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">#{r.prosumerId}</td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatEnergy(r.energyGenerated)}</td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{formatEnergy(r.energyConsumed)}</td>
                            <td
                              className={cn(
                                "py-3 pr-4 font-medium",
                                r.netSurplus >= 0 ? "text-emerald-600 dark:text-emerald-400" : "text-amber-600 dark:text-amber-400"
                              )}
                            >
                              {r.netSurplus >= 0 ? "+" : ""}
                              {formatEnergy(r.netSurplus)}
                            </td>
                            <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(r.recordedAt)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  <div className="mt-4 flex items-center justify-between text-xs text-graphite-500 dark:text-graphite-400">
                    <span>
                      Page {data.number + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} total readings
                    </span>
                    <div className="flex gap-2">
                      <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                        <ChevronLeft className="h-3.5 w-3.5" />
                        Previous
                      </Button>
                      <Button variant="outline" size="sm" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>
                        Next
                        <ChevronRight className="h-3.5 w-3.5" />
                      </Button>
                    </div>
                  </div>
                </>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>
    </RoleShell>
  );
}
