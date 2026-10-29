import { AlertTriangle } from "lucide-react";
import { Dialog } from "./Dialog";
import { Button, type ButtonProps } from "./Button";

interface ConfirmDialogProps {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void;
  title: string;
  description: string;
  confirmLabel?: string;
  confirmVariant?: ButtonProps["variant"];
  loading?: boolean;
}

/**
 * The Admin Console and Operator control room never fire a destructive or
 * state-changing action (deactivate a user, cancel a trade, retry a
 * settlement, disable a node) directly from a button click — every one of
 * them routes through this confirmation dialog first.
 */
export function ConfirmDialog({
  open,
  onClose,
  onConfirm,
  title,
  description,
  confirmLabel = "Confirm",
  confirmVariant = "danger",
  loading,
}: ConfirmDialogProps) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={title}
      description={description}
      footer={
        <>
          <Button variant="outline" onClick={onClose} disabled={loading}>
            Cancel
          </Button>
          <Button variant={confirmVariant} onClick={onConfirm} loading={loading}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      <div className="flex items-center gap-3 rounded-lg border border-amber-500/20 bg-amber-500/5 px-3 py-2.5 text-xs text-amber-700 dark:text-amber-400">
        <AlertTriangle className="h-4 w-4 shrink-0" />
        This action takes effect immediately and is enforced by the backend, not just hidden in the UI.
      </div>
    </Dialog>
  );
}
