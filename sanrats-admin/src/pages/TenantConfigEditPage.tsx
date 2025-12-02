import React from "react";
import { Card, Spin } from "antd";
import { useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { message } from "antd";
import TenantConfigForm from "../components/TenantConfigForm";
import { tenantConfigAPI } from "../services/tenantConfigAPI";

export default function TenantConfigEditPage() {
  const navigate = useNavigate();
  const { tenantId } = useParams<{ tenantId: string }>();
  const queryClient = useQueryClient();

  const { data: config, isLoading } = useQuery({
    queryKey: ["tenant-config", tenantId],
    queryFn: () => tenantConfigAPI.get(tenantId!),
    enabled: !!tenantId,
  });

  const updateMutation = useMutation({
    mutationFn: (values: any) => tenantConfigAPI.update(tenantId!, values),
    onSuccess: () => {
      message.success("Tenant configuration updated successfully");
      queryClient.invalidateQueries({ queryKey: ["tenant-configs"] });
      queryClient.invalidateQueries({ queryKey: ["tenant-config", tenantId] });
      navigate("/tenants");
    },
    onError: () => {
      message.error("Failed to update tenant configuration");
    },
  });

  if (isLoading) {
    return (
      <Card>
        <div style={{ textAlign: "center", padding: "50px" }}>
          <Spin size="large" />
        </div>
      </Card>
    );
  }

  return (
    <Card title={`Edit Tenant Configuration - ${config?.tenant_name}`}>
      <TenantConfigForm
        tenantId={tenantId}
        initialValues={config}
        onSubmit={async (values) => {
          await updateMutation.mutateAsync(values);
        }}
        onCancel={() => navigate("/tenants")}
      />
    </Card>
  );
}
