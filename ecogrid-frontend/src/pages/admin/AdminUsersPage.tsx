import { useMemo, useState, type FormEvent } from "react";
import { motion } from "framer-motion";
import { toast } from "sonner";
import { ChevronLeft, ChevronRight, Users, UserPlus, Ban, UserX, UserCheck } from "lucide-react";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Select } from "@/components/ui/Select";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Dialog } from "@/components/ui/Dialog";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { SkeletonRow } from "@/components/ui/Skeleton";
import { ErrorState } from "@/components/ui/ErrorState";
import { EmptyState } from "@/components/ui/EmptyState";
import { RoleBadge, ProsumerStatusBadge } from "@/components/ui/StatusBadge";
import { useApiQuery } from "@/hooks/useApiQuery";
import { prosumerService } from "@/services/prosumer";
import { formatDateTime } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { Prosumer, ProsumerStatus, Role, CreateUserPayload } from "@/types";

const ROLE_OPTIONS: (Role | "ALL")[] = ["ALL", "ADMIN", "PROSUMER", "BUYER", "OPERATOR"];

interface PendingAction {
  prosumer: Prosumer;
  nextStatus: ProsumerStatus;
  title: string;
  description: string;
}

const emptyForm: CreateUserPayload = {
  name: "",
  email: "",
  password: "",
  gridNodeId: "",
  accountType: "PROSUMER",
};

export default function AdminUsersPage() {
  const [page, setPage] = useState(0);
  const [roleFilter, setRoleFilter] = useState<Role | "ALL">("ALL");
  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState<CreateUserPayload>(emptyForm);
  const [formErrors, setFormErrors] = useState<Record<string, string>>({});
  const [submitting, setSubmitting] = useState(false);
  const [pendingAction, setPendingAction] = useState<PendingAction | null>(null);
  const [actionLoading, setActionLoading] = useState(false);

  const { data, loading, error, refetch } = useApiQuery(() => prosumerService.list(page, 20), [page]);

  const filteredUsers = useMemo(() => {
    if (!data) return [];
    if (roleFilter === "ALL") return data.content;
    return data.content.filter((p) => p.role === roleFilter);
  }, [data, roleFilter]);

  function update<K extends keyof CreateUserPayload>(key: K, value: CreateUserPayload[K]) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  function validateForm(): boolean {
    const next: Record<string, string> = {};
    if (!form.name.trim()) next.name = "Name is required";
    if (!form.email) next.email = "Email is required";
    else if (!/^\S+@\S+\.\S+$/.test(form.email)) next.email = "Enter a valid email address";
    if (!form.password || form.password.length < 8) next.password = "Password must be at least 8 characters";
    if (!form.gridNodeId.trim()) next.gridNodeId = "Grid node ID is required";
    setFormErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    if (!validateForm()) return;
    setSubmitting(true);
    try {
      await prosumerService.create(form);
      toast.success(`${form.name} was provisioned as ${form.accountType}`);
      setCreateOpen(false);
      setForm(emptyForm);
      setFormErrors({});
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      if (apiError.code === "DUPLICATE_EMAIL") {
        setFormErrors({ email: apiError.message });
      } else {
        setFormErrors({ form: apiError.message || "Could not create user" });
      }
    } finally {
      setSubmitting(false);
    }
  }

  function requestStatusChange(prosumer: Prosumer, nextStatus: ProsumerStatus) {
    const copy: Record<ProsumerStatus, { title: string; description: string }> = {
      ACTIVE: {
        title: "Activate user?",
        description: `${prosumer.name} (${prosumer.email}) will regain full access to the platform immediately.`,
      },
      SUSPENDED: {
        title: "Suspend user?",
        description: `${prosumer.name} (${prosumer.email}) will be temporarily unable to sign in until reactivated.`,
      },
      DEACTIVATED: {
        title: "Deactivate user?",
        description: `${prosumer.name} (${prosumer.email}) will immediately lose access to their account. This can be reversed later by activating them again.`,
      },
    };
    setPendingAction({ prosumer, nextStatus, ...copy[nextStatus] });
  }

  async function confirmStatusChange() {
    if (!pendingAction) return;
    setActionLoading(true);
    try {
      await prosumerService.updateStatus(pendingAction.prosumer.prosumerId, { status: pendingAction.nextStatus });
      toast.success(`${pendingAction.prosumer.name} is now ${pendingAction.nextStatus.toLowerCase()}`);
      setPendingAction(null);
      refetch();
    } catch (err) {
      const apiError = err as NormalizedApiError;
      toast.error(apiError.message || "Could not update user status");
    } finally {
      setActionLoading(false);
    }
  }

  return (
    <RoleShell title="Users">
      <div className="space-y-6">
        <motion.div initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.3 }}>
          <Card>
            <CardHeader>
              <div>
                <CardTitle>User directory</CardTitle>
                <CardDescription>Every account provisioned on the platform, across all roles</CardDescription>
              </div>
              <div className="flex items-center gap-2">
                <div className="w-40">
                  <Select value={roleFilter} onChange={(e) => setRoleFilter(e.target.value as Role | "ALL")}>
                    {ROLE_OPTIONS.map((r) => (
                      <option key={r} value={r}>
                        {r === "ALL" ? "All roles" : r}
                      </option>
                    ))}
                  </Select>
                </div>
                <Button onClick={() => setCreateOpen(true)}>
                  <UserPlus className="h-4 w-4" />
                  Create user
                </Button>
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

              {!loading && !error && filteredUsers.length === 0 && (
                <EmptyState icon={Users} title="No users found" description="Try a different role filter." />
              )}

              {!loading && !error && filteredUsers.length > 0 && (
                <>
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-graphite-100 text-xs uppercase tracking-wide text-graphite-400 dark:border-graphite-800">
                          <th className="pb-3 pr-4 font-medium">Name</th>
                          <th className="pb-3 pr-4 font-medium">Email</th>
                          <th className="pb-3 pr-4 font-medium">Role</th>
                          <th className="pb-3 pr-4 font-medium">Status</th>
                          <th className="pb-3 pr-4 font-medium">Grid Node</th>
                          <th className="pb-3 pr-4 font-medium">Created</th>
                          <th className="pb-3 pr-4 font-medium text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {filteredUsers.map((p) => (
                          <tr key={p.prosumerId} className="border-b border-graphite-100 last:border-0 dark:border-graphite-800">
                            <td className="py-3 pr-4 font-medium text-graphite-900 dark:text-graphite-100">{p.name}</td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{p.email}</td>
                            <td className="py-3 pr-4">
                              <RoleBadge role={p.role} />
                            </td>
                            <td className="py-3 pr-4">
                              <ProsumerStatusBadge status={p.status} />
                            </td>
                            <td className="py-3 pr-4 text-graphite-600 dark:text-graphite-400">{p.gridNodeId}</td>
                            <td className="py-3 pr-4 text-graphite-500 dark:text-graphite-400">{formatDateTime(p.createdAt)}</td>
                            <td className="py-3 pr-4">
                              <div className="flex justify-end gap-2">
                                {p.status === "ACTIVE" && (
                                  <>
                                    <Button variant="outline" size="sm" onClick={() => requestStatusChange(p, "SUSPENDED")}>
                                      <Ban className="h-3.5 w-3.5" />
                                      Suspend
                                    </Button>
                                    <Button variant="danger" size="sm" onClick={() => requestStatusChange(p, "DEACTIVATED")}>
                                      <UserX className="h-3.5 w-3.5" />
                                      Deactivate
                                    </Button>
                                  </>
                                )}
                                {(p.status === "SUSPENDED" || p.status === "DEACTIVATED") && (
                                  <Button variant="outline" size="sm" onClick={() => requestStatusChange(p, "ACTIVE")}>
                                    <UserCheck className="h-3.5 w-3.5" />
                                    Activate
                                  </Button>
                                )}
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  {data && (
                    <div className="mt-4 flex items-center justify-between text-xs text-graphite-500 dark:text-graphite-400">
                      <span>
                        Page {data.number + 1} of {Math.max(data.totalPages, 1)} · {data.totalElements} total users
                      </span>
                      <div className="flex gap-2">
                        <Button variant="outline" size="sm" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                          <ChevronLeft className="h-3.5 w-3.5" />
                          Previous
                        </Button>
                        <Button
                          variant="outline"
                          size="sm"
                          disabled={page + 1 >= data.totalPages}
                          onClick={() => setPage((p) => p + 1)}
                        >
                          Next
                          <ChevronRight className="h-3.5 w-3.5" />
                        </Button>
                      </div>
                    </div>
                  )}
                </>
              )}
            </CardContent>
          </Card>
        </motion.div>
      </div>

      <Dialog
        open={createOpen}
        onClose={() => {
          setCreateOpen(false);
          setFormErrors({});
        }}
        title="Create user"
        description="Provision an account directly — as an admin you can assign any role."
      >
        <form onSubmit={handleCreate} className="space-y-4" noValidate>
          <div>
            <Label>Full name</Label>
            <Input value={form.name} onChange={(e) => update("name", e.target.value)} error={formErrors.name} placeholder="Anita Rao" />
            <FieldError>{formErrors.name}</FieldError>
          </div>
          <div>
            <Label>Email</Label>
            <Input
              type="email"
              value={form.email}
              onChange={(e) => update("email", e.target.value)}
              error={formErrors.email}
              placeholder="you@ecogrid.dev"
            />
            <FieldError>{formErrors.email}</FieldError>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label>Grid node ID</Label>
              <Input
                value={form.gridNodeId}
                onChange={(e) => update("gridNodeId", e.target.value)}
                error={formErrors.gridNodeId}
                placeholder="NODE-NLR-014"
              />
              <FieldError>{formErrors.gridNodeId}</FieldError>
            </div>
            <div>
              <Label>Account type</Label>
              <Select value={form.accountType} onChange={(e) => update("accountType", e.target.value as Role)}>
                <option value="ADMIN">Admin</option>
                <option value="PROSUMER">Prosumer</option>
                <option value="BUYER">Buyer</option>
                <option value="OPERATOR">Operator</option>
              </Select>
            </div>
          </div>
          <div>
            <Label>Password</Label>
            <Input
              type="password"
              value={form.password}
              onChange={(e) => update("password", e.target.value)}
              error={formErrors.password}
              placeholder="At least 8 characters"
            />
            <FieldError>{formErrors.password}</FieldError>
          </div>

          {formErrors.form && (
            <div className="rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-600 dark:text-rose-300">
              {formErrors.form}
            </div>
          )}

          <div className="flex justify-end gap-3 pt-2">
            <Button type="button" variant="outline" onClick={() => setCreateOpen(false)} disabled={submitting}>
              Cancel
            </Button>
            <Button type="submit" loading={submitting}>
              <UserPlus className="h-4 w-4" />
              Create user
            </Button>
          </div>
        </form>
      </Dialog>

      <ConfirmDialog
        open={pendingAction !== null}
        onClose={() => setPendingAction(null)}
        onConfirm={confirmStatusChange}
        title={pendingAction?.title ?? ""}
        description={pendingAction?.description ?? ""}
        confirmLabel={pendingAction?.nextStatus === "ACTIVE" ? "Activate" : pendingAction?.nextStatus === "SUSPENDED" ? "Suspend" : "Deactivate"}
        confirmVariant={pendingAction?.nextStatus === "ACTIVE" ? "primary" : "danger"}
        loading={actionLoading}
      />
    </RoleShell>
  );
}
