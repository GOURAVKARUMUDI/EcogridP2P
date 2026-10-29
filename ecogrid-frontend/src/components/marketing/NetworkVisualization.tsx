import { motion } from "framer-motion";

// A stylised, animated view of a microgrid mesh — prosumers (green nodes)
// feeding surplus to consumers (cyan nodes) through the platform's central
// matching hub. Pure decorative SVG/CSS, no external assets.
const NODES = [
  { x: 12, y: 20, type: "prosumer" },
  { x: 78, y: 12, type: "consumer" },
  { x: 90, y: 55, type: "prosumer" },
  { x: 55, y: 85, type: "consumer" },
  { x: 8, y: 70, type: "consumer" },
  { x: 30, y: 45, type: "prosumer" },
  { x: 65, y: 38, type: "consumer" },
] as const;

export function NetworkVisualization() {
  return (
    <div className="relative aspect-square w-full max-w-lg">
      <svg viewBox="0 0 100 100" className="absolute inset-0 h-full w-full">
        {NODES.map((node, i) => (
          <motion.line
            key={i}
            x1="50"
            y1="50"
            x2={node.x}
            y2={node.y}
            stroke="currentColor"
            strokeWidth="0.3"
            className="text-emerald-500/30"
            initial={{ pathLength: 0, opacity: 0 }}
            animate={{ pathLength: 1, opacity: 1 }}
            transition={{ duration: 1.2, delay: i * 0.1 }}
          />
        ))}
      </svg>

      {/* Central hub */}
      <motion.div
        initial={{ scale: 0, opacity: 0 }}
        animate={{ scale: 1, opacity: 1 }}
        transition={{ duration: 0.5 }}
        className="absolute left-1/2 top-1/2 flex h-16 w-16 -translate-x-1/2 -translate-y-1/2 items-center justify-center rounded-2xl bg-emerald-600 shadow-glow"
      >
        <span className="text-[10px] font-bold uppercase tracking-wide text-white">EcoGrid</span>
      </motion.div>

      {NODES.map((node, i) => (
        <motion.div
          key={i}
          initial={{ scale: 0, opacity: 0 }}
          animate={{ scale: 1, opacity: 1 }}
          transition={{ duration: 0.4, delay: 0.3 + i * 0.08 }}
          className="absolute flex -translate-x-1/2 -translate-y-1/2 flex-col items-center gap-1"
          style={{ left: `${node.x}%`, top: `${node.y}%` }}
        >
          <span
            className={
              "h-3 w-3 animate-pulse-dot rounded-full ring-4 " +
              (node.type === "prosumer"
                ? "bg-emerald-500 ring-emerald-500/20"
                : "bg-cyan-400 ring-cyan-400/20")
            }
            style={{ animationDelay: `${i * 0.3}s` }}
          />
        </motion.div>
      ))}
    </div>
  );
}
