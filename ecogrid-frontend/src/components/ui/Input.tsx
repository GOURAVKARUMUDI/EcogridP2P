import { forwardRef, type InputHTMLAttributes } from "react";
import { cn } from "@/utils/cn";

export interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  error?: string;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(({ className, error, ...props }, ref) => {
  return (
    <input
      ref={ref}
      className={cn(
        "h-11 w-full rounded-lg border bg-white px-3.5 text-sm text-graphite-900 placeholder:text-graphite-400 transition-colors focus:outline-none focus:ring-2 focus:ring-emerald-500/40 dark:bg-graphite-850 dark:text-graphite-100 dark:placeholder:text-graphite-500",
        error
          ? "border-rose-500 focus:ring-rose-500/30"
          : "border-graphite-300 focus:border-emerald-500 dark:border-graphite-600",
        className
      )}
      {...props}
    />
  );
});
Input.displayName = "Input";

export function FieldError({ children }: { children?: string }) {
  if (!children) return null;
  return <p className="mt-1.5 text-xs font-medium text-rose-500">{children}</p>;
}

export function Label({ className, ...props }: React.LabelHTMLAttributes<HTMLLabelElement>) {
  return (
    <label
      className={cn("mb-1.5 block text-sm font-medium text-graphite-700 dark:text-graphite-300", className)}
      {...props}
    />
  );
}
