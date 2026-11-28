import { useState, type FormEvent } from "react";
import { Mail, Calendar, Save } from "lucide-react";
import { toast } from "sonner";
import { RoleShell } from "@/components/layout/RoleShell";
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/Card";
import { Button } from "@/components/ui/Button";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { RoleBadge, ProsumerStatusBadge } from "@/components/ui/StatusBadge";
import { useAuth } from "@/context/AuthContext";
import { prosumerService } from "@/services/prosumer";
import { formatDateTime } from "@/utils/format";
import type { NormalizedApiError } from "@/services/api";
import type { Prosumer } from "@/types";

export default function BuyerProfilePage() {
  const { prosumer, updateProsumer } = useAuth();
  const [profile, setProfile] = useState<Prosumer | null>(prosumer);
  const [name, setName] = useState(profile?.name ?? "");
  const [gridNodeId, setGridNodeId] = useState(profile?.gridNodeId ?? "");
  const [errors, setErrors] = useState<{ name?: string; gridNodeId?: string; form?: string }>({});
  const [saving, setSaving] = useState(false);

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
    setSaving(true);
    try {
      const updated = await prosumerService.update(profile.prosumerId, { name: name.trim(), gridNodeId: gridNodeId.trim() });
      setProfile(updated);
      updateProsumer(updated);
      setName(updated.name);
      setGridNodeId(updated.gridNodeId);
      toast.success("Profile updated");
    } catch (err) {
      const apiError = err as NormalizedApiError;
      setErrors({ form: apiError.message || "Could not update profile" });
      toast.error(apiError.message || "Could not update profile");
    } finally {
      setSaving(false);
    }
  }

  return (
    <RoleShell title="Profile">
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <div>
              <CardTitle>Account details</CardTitle>
              <CardDescription>Read-only information tied to your account.</CardDescription>
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="flex items-center gap-3 text-sm">
              <Mail className="h-4 w-4 text-graphite-400" />
              <span className="text-graphite-700 dark:text-graphite-300">{profile.email}</span>
            </div>
            <div className="flex items-center gap-3">
              <span className="text-sm text-graphite-500 dark:text-graphite-400">Role</span>
              <RoleBadge role={profile.role} />
            </div>
            <div className="flex items-center gap-3">
              <span className="text-sm text-graphite-500 dark:text-graphite-400">Status</span>
              <ProsumerStatusBadge status={profile.status} />
            </div>
            <div className="flex items-center gap-3 text-sm">
              <Calendar className="h-4 w-4 text-graphite-400" />
              <span className="text-graphite-700 dark:text-graphite-300">
                Member since {formatDateTime(profile.createdAt)}
              </span>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <div>
              <CardTitle>Edit profile</CardTitle>
              <CardDescription>Update your display name and grid node.</CardDescription>
            </div>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit} noValidate>
              <div className="mb-4">
                <Label>Name</Label>
                <Input value={name} onChange={(e) => setName(e.target.value)} error={errors.name} />
                <FieldError>{errors.name}</FieldError>
              </div>
              <div className="mb-4">
                <Label>Grid node ID</Label>
                <Input value={gridNodeId} onChange={(e) => setGridNodeId(e.target.value)} error={errors.gridNodeId} />
                <FieldError>{errors.gridNodeId}</FieldError>
              </div>
              {errors.form && (
                <div className="mb-4 rounded-lg border border-rose-500/30 bg-rose-500/10 px-3 py-2.5 text-sm text-rose-600 dark:text-rose-400">
                  {errors.form}
                </div>
              )}
              <Button type="submit" loading={saving}>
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
