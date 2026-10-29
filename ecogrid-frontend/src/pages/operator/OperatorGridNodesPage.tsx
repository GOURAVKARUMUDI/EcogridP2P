import { motion } from "framer-motion";
import { Network, RadioTower } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { GridNodeStatusBadge, RoleBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { useInterval } from "@/hooks/useInterval";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { buildGridNodeSummaries, latestByProsumer } from "@/utils/gridNodes";
import { formatDateTime, formatEnergy } from "@/utils/format";

const POLL_INTERVAL_MS = 15000;

async function fetchGridNodes() {
  const [prosumersPage, readingsPage] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
  ]);
  return buildGridNodeSummaries(prosumersPage.content, latestByProsumer(readingsPage.content));
}

export default function OperatorGridNodesPage() {
  const { data: nodes, loading, error, refetch } = useApiQuery(fetchGridNodes, []);

  useInterval(() => refetch(), POLL_INTERVAL_MS);

  return (
    <RoleShell title="Grid Nodes">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Grid node monitoring</CardTitle>
                <CardDescription>
                  Platform-wide, read-only view. A node's identity and liveness are derived from its owning
                  Prosumer account and its most recent telemetry reading — the Operator role monitors nodes but
                  cannot deactivate accounts or disable nodes (that requires an Admin).
                </CardDescription>
              </div>
              <div className="flex h-8 shrink-0 items-center gap-1.5 rounded-full border border-cyan-500/30 bg-cyan-500/10 px-3 text-xs font-medium text-cyan-300">
                <span className="h-1.5 w-1.5 animate-pulse-dot rounded-full bg-current" />
                Live
              </div>
            </CardHeader>
            <CardContent>
              {loading && (
                <div className="-mx-5">
                  {Array.from({ length: 6 }).map((_, i) => (
                    <SkeletonRow key={i} />
                  ))}
                </div>
              )}

              {!loading && error && <ErrorState message={error} onRetry={refetch} />}

              {!loading && !error && nodes && nodes.length === 0 && (
                <EmptyState icon={Network} title="No grid nodes yet" description="Grid nodes appear once a prosumer account is registered." />
              )}

              {!loading && !error && nodes && nodes.length > 0 && (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-graphite-800 text-xs uppercase tracking-wide text-graphite-500">
                        <th className="pb-3 pr-4 font-medium">Grid Node ID</th>
                        <th className="pb-3 pr-4 font-medium">Owner</th>
                        <th className="pb-3 pr-4 font-medium">Status</th>
                        <th className="pb-3 pr-4 font-medium">Last reading</th>
                        <th className="pb-3 pr-4 font-medium">Last generated / consumed</th>
                      </tr>
                    </thead>
                    <tbody>
                      {nodes.map((node) => (
                        <tr key={node.gridNodeId} className="border-b border-graphite-800/60 last:border-0">
                          <td className="py-3 pr-4 font-mono text-xs font-medium text-graphite-100">{node.gridNodeId}</td>
                          <td className="py-3 pr-4">
                            <div className="flex items-center gap-2">
                              <span className="text-graphite-300">{node.ownerName}</span>
                              <RoleBadge role={node.ownerRole} />
                            </div>
                          </td>
                          <td className="py-3 pr-4">
                            <GridNodeStatusBadge status={node.status} />
                          </td>
                          <td className="py-3 pr-4 text-graphite-400">
                            {node.lastReadingAt ? formatDateTime(node.lastReadingAt) : <span className="text-graphite-500">No data</span>}
                          </td>
                          <td className="py-3 pr-4 font-mono text-graphite-300">
                            {node.lastGenerated !== null && node.lastConsumed !== null ? (
                              <span className="inline-flex items-center gap-1.5">
                                <RadioTower className="h-3 w-3 text-graphite-500" />
                                {formatEnergy(node.lastGenerated)} / {formatEnergy(node.lastConsumed)}
                              </span>
                            ) : (
                              "—"
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>
    </RoleShell>
  );
}
