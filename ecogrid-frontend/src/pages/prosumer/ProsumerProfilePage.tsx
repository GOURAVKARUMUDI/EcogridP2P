import { useState, type FormEvent } from "react";
import { Mail, User2, Calendar, Save } from "lucide-react";
import { toast } from "sonner";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { ProsumerStatusBadge, RoleBadge } from "@/components/ui/StatusBadge";
import { RoleShell } from "@/components/layout/RoleShell";
import { useAuth } from "@/context/AuthContext";
import { prosumerService } from "@/services/prosumer";
import { formatDateTime } from "@/utils/format";
import type { Prosumer } from "@/types";
import type { NormalizedApiError } from "@/services/api";

function ReadOnlyRow({ label, value, icon: Icon }: { label: string; value: React.ReactNode; icon: typeof Mail }) {
  return (
    <div className="flex items-center justify-between gap-4 border-b border-graphite-50 py-3.5 last:border-0 dark:border-graphite-800/60">
      <span className="flex items-center gap-2 text-sm text-graphite-500 dark:text-graphite-400">
        <Icon className="h-4 w-4" />
        {label}
      </span>
      <span className="text-sm font-medium text-graphite-900 dark:text-graphite-100">{value}</span>
    </div>
  );
}

export default function ProsumerProfilePage() {
  const { prosumer, updateProsumer } = useAuth();
  const [profile, setProfile] = useState<Prosumer | null>(prosumer);

  const [name, setName] = useState(profile?.name ?? "");
  const [gridNodeId, setGridNodeId] = useState(profile?.gridNodeId ?? "");
  const [errors, setErrors] = useState<{ name?: string; gridNodeId?: string; form?: string }>({});
  const [submitting, setSubmitting] = useState(false);

  if (!profile) return null;

  function validate(): boolean {
    const next: typeof errors = {};
    if (!name.trim()) next.name = "Name is required";
    if (!gridNodeId.trim()) next.gridNodeId = "Grid node ID is required";
    setErrors(next);
    return Object.keys(next).length === 0;
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!profile || !validate()) return;
    setSubmitting(true);
    try {
      const updated = await prosumerService.update(profile.prosumerId, { name: name.trim(), gridNodeId: gridNodeId.trim() });
      setProfile(updated);
      updateProsumer(updated);
      setName(updated.name);
      setGridNodeId(updated.gridNodeId);
      setErrors({});
      toast.success("Profile updated");
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Failed to update profile" });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <RoleShell title="Profile">
      <div className="mx-auto max-w-2xl space-y-6">
        <div>
          <h2 className="text-lg font-semibold text-graphite-900 dark:text-white">Your profile</h2>
          <p className="text-sm text-graphite-500 dark:text-graphite-400">Account details and editable information</p>
        </div>

        <Card>
          <CardHeader>
            <CardTitle>Account details</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="divide-y divide-graphite-50 dark:divide-graphite-800/60">
              <ReadOnlyRow label="Email" value={profile.email} icon={Mail} />
              <ReadOnlyRow label="Role" value={<RoleBadge role={profile.role} />} icon={User2} />
              <ReadOnlyRow label="Status" value={<ProsumerStatusBadge status={profile.status} />} icon={User2} />
              <ReadOnlyRow label="Created" value={formatDateTime(profile.createdAt)} icon={Calendar} />
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div>
              <CardTitle>Edit profile</CardTitle>
              <CardDescription>Update your display name and grid node ID</CardDescription>
            </div>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <Label htmlFor="name">Name</Label>
                <Input id="name" value={name} onChange={(e) => setName(e.target.value)} error={errors.name} placeholder="Your name" />
                <FieldError>{errors.name}</FieldError>
              </div>
              <div>
                <Label htmlFor="gridNodeId">Grid node ID</Label>
                <Input
                  id="gridNodeId"
                  value={gridNodeId}
                  onChange={(e) => setGridNodeId(e.target.value)}
                  error={errors.gridNodeId}
                  placeholder="e.g. NODE-014"
                />
                <FieldError>{errors.gridNodeId}</FieldError>
              </div>
              <FieldError>{errors.form}</FieldError>
              <Button type="submit" loading={submitting}>
                <Save className="h-4 w-4" />
                Save changes
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>
    </RoleShell>
  );
}
