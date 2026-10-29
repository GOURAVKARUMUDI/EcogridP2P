import { useMemo } from "react";
import { motion } from "framer-motion";
import { HeartPulse, Server, Clock, CheckCircle2, XCircle } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { StatCard } from "@/components/dashboard/StatCard";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { Badge } from "@/components/ui/Badge";
import { cn } from "@/utils/cn";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { adminService } from "@/services/admin";
import { formatDateTime } from "@/utils/format";

const LIVE_POLL_MS = 10_000;

export default function AdminServiceHealthPage() {
  const { data: health, loading, error, refetch } = useApiQuery(() => adminService.serviceHealth(), []);

  useInterval(() => refetch(), LIVE_POLL_MS);

  const grouped = useMemo(() => {
    if (!health) return [];
    const map = new Map<string, typeof health.services>();
    for (const entry of health.services) {
      const list = map.get(entry.serviceName) ?? [];
      list.push(entry);
      map.set(entry.serviceName, list);
    }
    return Array.from(map.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  }, [health]);

  return (
    <RoleShell title="Service Health">
      <div className="space-y-6">
        {loading && (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            {Array.from({ length: 3 }).map((_, i) => (
              <SkeletonCard key={i} />
            ))}
          </div>
        )}

        {!loading && error && <ErrorState message={error} onRetry={refetch} />}

        {!loading && !error && health && (
          <>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <StatCard label="Services up" value={String(health.upCount)} icon={CheckCircle2} accent="emerald" index={0} />
              <StatCard label="Services down" value={String(health.downCount)} icon={XCircle} accent={health.downCount > 0 ? "amber" : "graphite"} index={1} />
              <StatCard label="Last checked" value={formatDateTime(health.checkedAt)} icon={Clock} accent="cyan" index={2} />
            </div>

            <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.1 }}>
              <Card>
                <CardHeader>
                  <div>
                    <CardTitle>Registered instances</CardTitle>
                    <CardDescription>Live probe of every Eureka-registered service instance, grouped by service</CardDescription>
                  </div>
                  <div className="flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-2.5 py-1 text-xs font-medium text-cyan-600 dark:text-cyan-400">
                    <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
                    Live
                  </div>
                </CardHeader>
                <CardContent>
                  {grouped.length === 0 ? (
                    <p className="py-8 text-center text-sm text-graphite-500 dark:text-graphite-400">No service instances registered.</p>
                  ) : (
                    <div className="space-y-6">
                      {grouped.map(([serviceName, entries]) => (
                        <div key={serviceName}>
                          <div className="mb-2 flex items-center gap-2">
                            <Server className="h-4 w-4 text-graphite-400" />
                            <h4 className="text-sm font-semibold text-graphite-900 dark:text-graphite-100">{serviceName}</h4>
                            <span className="text-xs text-graphite-400">
                              {entries.length} instance{entries.length !== 1 ? "s" : ""}
                            </span>
                          </div>
                          <div className="overflow-x-auto">
                            <table className="w-full text-left text-sm">
                              <thead>
                                <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                                  <th className="pb-2 pr-4 font-medium">Instance</th>
                                  <th className="pb-2 pr-4 font-medium">URI</th>
                                  <th className="pb-2 pr-4 font-medium">Status</th>
                                  <th className="pb-2 pr-4 font-medium">Response Time</th>
                                  <th className="pb-2 pr-4 font-medium">Checked At</th>
                                </tr>
                              </thead>
                              <tbody>
                                {entries.map((e) => (
                                  <tr key={e.instanceId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                                    <td className="py-2.5 pr-4 font-medium text-graphite-900 dark:text-graphite-100">{e.instanceId}</td>
                                    <td className="py-2.5 pr-4 font-mono text-xs text-graphite-500 dark:text-graphite-400">{e.uri}</td>
                                    <td className="py-2.5 pr-4">
                                      <Badge variant={e.status === "UP" ? "emerald" : "rose"} className="gap-1.5">
                                        <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
                                        {e.status}
                                      </Badge>
                                    </td>
                                    <td className={cn("py-2.5 pr-4", e.status === "UP" ? "text-graphite-600 dark:text-graphite-400" : "text-graphite-400 dark:text-graphite-600")}>
                                      {e.status === "UP" ? `${e.responseTimeMs} ms` : "—"}
                                    </td>
                                    <td className="py-2.5 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(e.checkedAt)}</td>
                                  </tr>
                                ))}
                              </tbody>
                            </table>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>
            </motion.div>
          </>
        )}

        {!loading && !error && !health && (
          <div className="flex items-center justify-center py-14 text-sm text-graphite-500 dark:text-graphite-400">
            <HeartPulse className="mr-2 h-4 w-4" />
            No health data available.
          </div>
        )}
      </div>
    </RoleShell>
  );
}
