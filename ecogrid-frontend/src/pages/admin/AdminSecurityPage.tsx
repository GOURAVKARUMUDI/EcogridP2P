import { useState } from "react";
import { motion } from "framer-motion";
import { Lock, ChevronLeft, ChevronRight } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Badge } from "@/components/ui/Badge";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { useApiQuery } from "@/hooks/useApiQuery";
import { prosumerService } from "@/services/prosumer";
import { formatDateTime } from "@/utils/format";
import type { AuditEventType } from "@/types";

const EVENT_STYLES: Record<AuditEventType, "emerald" | "cyan" | "amber" | "rose" | "neutral"> = {
  LOGIN_SUCCESS: "emerald",
  LOGIN_FAILURE: "rose",
  USER_DEACTIVATED: "rose",
  USER_DELETED_BY_ADMIN: "rose",
  USER_CREATED_BY_ADMIN: "cyan",
  USER_ACTIVATED: "cyan",
  REGISTER: "neutral",
  USER_UPDATED: "neutral",
};

function eventLabel(eventType: AuditEventType): string {
  return eventType
    .toLowerCase()
    .split("_")
    .map((w) => w[0].toUpperCase() + w.slice(1))
    .join(" ");
}

export default function AdminSecurityPage() {
  const [page, setPage] = useState(0);
  const { data, loading, error, refetch } = useApiQuery(() => prosumerService.auditLogs(page, 50), [page]);

  return (
    <RoleShell title="Security">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Audit trail</CardTitle>
                <CardDescription>Every authentication event and admin action recorded on the platform</CardDescription>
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
                <EmptyState icon={Lock} title="No audit events yet" />
              )}

              {!loading && !error && data && data.content.length > 0 && (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                          <th className="pb-3 pr-4 font-medium">Event</th>
                          <th className="pb-3 pr-4 font-medium">Actor</th>
                          <th className="pb-3 pr-4 font-medium">Target</th>
                          <th className="pb-3 pr-4 font-medium">Details</th>
                          <th className="pb-3 pr-4 font-medium">When</th>
                        </tr>
                      </thead>
                      <tbody>
                        {data.content.map((log) => (
                          <tr key={log.auditId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                            <td className="py-3 pr-4">
                              <Badge variant={EVENT_STYLES[log.eventType] ?? "neutral"}>{eventLabel(log.eventType)}</Badge>
                            </td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">
                              {log.actorEmail ? (
                                <>
                                  {log.actorEmail}
                                  {log.actorProsumerId !== null && (
                                    <span className="ml-1 text-xs text-graphite-400">#{log.actorProsumerId}</span>
                                  )}
                                </>
                              ) : (
                                <span className="text-graphite-400">Unknown</span>
                              )}
                            </td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">
                              {log.targetType ? `${log.targetType} ${log.targetId ?? ""}`.trim() : "—"}
                            </td>
                            <td className="max-w-xs truncate py-3 pr-4 text-graphite-500 dark:text-graphite-400" title={log.details ?? undefined}>
                              {log.details ?? "—"}
                            </td>
                            <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(log.createdAt)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  <div className="mt-4 flex items-center justify-between text-xs text-graphite-500 dark:text-graphite-400">
                    <span>
                      Page {data.number + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} total events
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
