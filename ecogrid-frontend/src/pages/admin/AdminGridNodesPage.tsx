import { useState } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { Network, PowerOff } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { GridNodeStatusBadge, RoleBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { prosumerService } from "@/services/prosumer";
import { telemetryService } from "@/services/telemetry";
import { buildGridNodeSummaries, latestByProsumer } from "@/utils/gridNodes";
import { formatDateTime, formatEnergy } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { GridNodeSummary } from "@/types";

async function fetchGridNodes() {
  const [prosumersPage, readingsPage] = await Promise.all([
    prosumerService.list(0, 100),
    telemetryService.allReadings(0, 100),
  ]);
  const latest = latestByProsumer(readingsPage.content);
  return buildGridNodeSummaries(prosumersPage.content, latest);
}

export default function AdminGridNodesPage() {
  const { data: nodes, loading, error, refetch } = useApiQuery(fetchGridNodes, []);
  const [pendingNode, setPendingNode] = useState<GridNodeSummary | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  async function confirmDisable() {
    if (!pendingNode) return;
    setActionLoading(true);
    try {
      await prosumerService.updateStatus(pendingNode.ownerProsumerId, { status: "DEACTIVATED" });
      toast.success(`${pendingNode.gridNodeId} was disabled (owner account deactivated)`);
      setPendingNode(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not disable grid node");
    } finally {
      setActionLoading(false);
    }
  }

  return (
    <RoleShell title="Grid Nodes">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>Grid node registry</CardTitle>
                <CardDescription>
                  EcoGrid has no separate grid-node entity — a node's identity and liveness are derived from its
                  owning Prosumer account and its most recent telemetry reading.
                </CardDescription>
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
                      <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                        <th className="pb-3 pr-4 font-medium">Grid Node ID</th>
                        <th className="pb-3 pr-4 font-medium">Owner</th>
                        <th className="pb-3 pr-4 font-medium">Status</th>
                        <th className="pb-3 pr-4 font-medium">Last reading</th>
                        <th className="pb-3 pr-4 font-medium">Last generated / consumed</th>
                        <th className="pb-3 pr-4 font-medium text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {nodes.map((node) => (
                        <tr key={node.gridNodeId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                          <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">{node.gridNodeId}</td>
                          <td className="py-3 pr-4">
                            <div className="flex items-center gap-2">
                              <span className="text-graphite-700 dark:text-graphite-300">{node.ownerName}</span>
                              <RoleBadge role={node.ownerRole} />
                            </div>
                          </td>
                          <td className="py-3 pr-4">
                            <GridNodeStatusBadge status={node.status} />
                          </td>
                          <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">
                            {node.lastReadingAt ? formatDateTime(node.lastReadingAt) : <span className="text-graphite-400 dark:text-graphite-500">No data yet</span>}
                          </td>
                          <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">
                            {node.lastGenerated !== null && node.lastConsumed !== null
                              ? `${formatEnergy(node.lastGenerated)} / ${formatEnergy(node.lastConsumed)}`
                              : "—"}
                          </td>
                          <td className="py-3 pr-4">
                            <div className="flex justify-end">
                              {node.ownerStatus === "ACTIVE" && (
                                <Button variant="danger" size="sm" onClick={() => setPendingNode(node)}>
                                  <PowerOff className="h-3.5 w-3.5" />
                                  Disable grid node
                                </Button>
                              )}
                            </div>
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

      <ConfirmDialog
        open={pendingNode !== null}
        onClose={() => setPendingNode(null)}
        onConfirm={confirmDisable}
        title="Disable grid node?"
        description={
          pendingNode
            ? `Grid node ${pendingNode.gridNodeId} is tied to the account of its owner, ${pendingNode.ownerName}. Because there is no separate node-level toggle, disabling it will deactivate that Prosumer's entire account, immediately revoking their access.`
            : ""
        }
        confirmLabel="Disable node"
        loading={actionLoading}
      />
    </RoleShell>
  );
}
