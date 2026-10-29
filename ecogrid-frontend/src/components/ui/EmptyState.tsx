import type { LucideIcon } from "lucide-react";
import { cn } from "@/utils/cn";

interface EmptyStateProps {
  icon: LucideIcon;
  title: string;
  description?: string;
  action?: React.ReactNode;
  className?: string;
}

export function EmptyState({ icon: Icon, title, description, action, className }: EmptyStateProps) {
  return (
    <div className={cn("flex flex-col items-center justify-center gap-3 px-6 py-14 text-center", className)}>
      <div className="flex h-12 w-12 items-center justify-center rounded-full bg-graphite-100 dark:bg-graphite-800">
        <Icon className="h-5 w-5 text-graphite-400" />
      </div>
      <div>
        <p className="text-sm font-medium text-graphite-800 dark:text-graphite-200">{title}</p>
        {description && <p className="mt-1 text-xs text-graphite-500 dark:text-graphite-400">{description}</p>}
      </div>
      {action}
    </div>
  );
}
