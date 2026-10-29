import { motion } from "framer-motion";
import { MonitorCheck, HeartPulse, CheckCircle2, XCircle, Clock } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Badge } from "@/components/ui/Badge";
import { StatCard } from "@/components/dashboard/StatCard";
import { SkeletonCard } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { adminService } from "@/services/admin";
import { formatDateTime } from "@/utils/format";

const POLL_INTERVAL_MS = 10000;

export default function OperatorSystemStatusPage() {
  const { data: health, loading, error, refetch } = useApiQuery(() => adminService.serviceHealth(), []);

  useInterval(() => refetch(), POLL_INTERVAL_MS);

  return (
    <RoleShell title="System Status">
      <div className="space-y-6">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-semibold text-white">
              <MonitorCheck className="h-5 w-5 text-cyan-400" />
              Platform service health
            </h2>
            <p className="text-sm text-graphite-400">Live Gateway probe of every registered service instance</p>
          </div>
          <div className="flex items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 py-1 text-xs font-medium text-cyan-300">
            <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
            Live
          </div>
        </div>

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
              <StatCard label="Checked at" value={formatDateTime(health.checkedAt)} icon={Clock} accent="cyan" index={2} />
            </div>

            <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3, delay: 0.1 }}>
              <Card>
                <CardHeader>
                  <div>
                    <CardTitle>Service instances</CardTitle>
                    <CardDescription>Every registered instance, pinged in real time — nothing here is simulated.</CardDescription>
                  </div>
                  <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-cyan-500/10 text-cyan-400">
                    <HeartPulse className="h-4 w-4" />
                  </div>
                </CardHeader>
                <CardContent className="p-0">
                  {health.services.length === 0 ? (
                    <EmptyState icon={HeartPulse} title="No service instances registered" />
                  ) : (
                    <div className="overflow-x-auto">
                      <table className="w-full text-left text-sm">
                        <thead>
                          <tr className="border-b border-graphite-800 text-xs uppercase tracking-wide text-graphite-500">
                            <th className="px-5 py-3 font-medium">Service</th>
                            <th className="px-5 py-3 font-medium">Instance</th>
                            <th className="px-5 py-3 font-medium">URI</th>
                            <th className="px-5 py-3 font-medium">Status</th>
                            <th className="px-5 py-3 font-medium">Response time</th>
                            <th className="px-5 py-3 font-medium">Checked at</th>
                          </tr>
                        </thead>
                        <tbody>
                          {health.services.map((svc) => (
                            <motion.tr
                              key={`${svc.serviceName}-${svc.instanceId}`}
                              initial={{ opacity: 0 }}
                              animate={{ opacity: 1 }}
                              className="border-b border-graphite-800/60 last:border-0"
                            >
                              <td className="px-5 py-3 font-medium text-graphite-100">{svc.serviceName}</td>
                              <td className="px-5 py-3 font-mono text-xs text-graphite-400">{svc.instanceId}</td>
                              <td className="px-5 py-3 font-mono text-xs text-graphite-500">{svc.uri}</td>
                              <td className="px-5 py-3">
                                <Badge variant={svc.status === "UP" ? "emerald" : "rose"} className="gap-1.5">
                                  <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
                                  {svc.status}
                                </Badge>
                              </td>
                              <td className="px-5 py-3 font-mono text-graphite-300">{svc.responseTimeMs}ms</td>
                              <td className="px-5 py-3 text-graphite-400">{formatDateTime(svc.checkedAt)}</td>
                            </motion.tr>
                          ))}
                        </tbody>
                      </table>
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
