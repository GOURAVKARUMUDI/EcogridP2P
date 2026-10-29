import type { Prosumer, TelemetryReading, GridNodeSummary, GridNodeStatus } from "@/types";

const ONLINE_THRESHOLD_MS = 5 * 60 * 1000; // 5 minutes
const WARNING_THRESHOLD_MS = 30 * 60 * 1000; // 30 minutes

/**
 * EcoGrid has no separate "grid node" entity in the backend — a grid node is
 * just the `gridNodeId` a Prosumer account is registered against, and its
 * liveness is derived from how recently that account submitted telemetry.
 * Used by the Admin and Operator consoles' "Grid Nodes" pages, and the
 * Prosumer's "My Grid Node" page. Nothing here is fabricated: a node with no
 * recent reading genuinely shows OFFLINE rather than a faked status.
 */
export function deriveGridNodeStatus(lastReadingAt: string | null): GridNodeStatus {
  if (!lastReadingAt) return "OFFLINE";
  const ageMs = Date.now() - new Date(lastReadingAt).getTime();
  if (ageMs <= ONLINE_THRESHOLD_MS) return "ONLINE";
  if (ageMs <= WARNING_THRESHOLD_MS) return "WARNING";
  return "OFFLINE";
}

export function buildGridNodeSummaries(
  prosumers: Prosumer[],
  latestByProsumerId: Map<string | number, TelemetryReading>
): GridNodeSummary[] {
  return prosumers.map((p) => {
    const latest = latestByProsumerId.get(p.prosumerId) ?? null;
    return {
      gridNodeId: p.gridNodeId,
      ownerProsumerId: p.prosumerId,
      ownerName: p.name,
      ownerRole: p.role,
      ownerStatus: p.status,
      status: deriveGridNodeStatus(latest?.recordedAt ?? null),
      lastReadingAt: latest?.recordedAt ?? null,
      lastGenerated: latest?.energyGenerated ?? null,
      lastConsumed: latest?.energyConsumed ?? null,
    };
  });
}

/** From a flat list of readings (newest-first or not), the most recent one per prosumer. */
export function latestByProsumer(readings: TelemetryReading[]): Map<string | number, TelemetryReading> {
  const map = new Map<string | number, TelemetryReading>();
  for (const r of readings) {
    const existing = map.get(r.prosumerId);
    if (!existing || new Date(r.recordedAt).getTime() > new Date(existing.recordedAt).getTime()) {
      map.set(r.prosumerId, r);
    }
  }
  return map;
}
