import React from "react";
import { Card } from "antd";
import { useNavigate } from "react-router-dom";
import { useMutation } from "@tanstack/react-query";
import { message } from "antd";
import TenantConfigForm from "../components/TenantConfigForm";
import { tenantConfigAPI } from "../services/tenantConfigAPI";

export default function TenantConfigCreatePage() {
  const navigate = useNavigate();

  const createMutation = useMutation({
    mutationFn: (values: any) => tenantConfigAPI.create(values),
    onSuccess: () => {
      message.success("Tenant configuration created successfully");
      navigate("/tenants");
    },
    onError: () => {
      message.error("Failed to create tenant configuration");
    },
  });

  return (
    <Card title="Create Tenant Configuration">
      <TenantConfigForm
        onSubmit={async (values) => {
          await createMutation.mutateAsync(values);
        }}
        onCancel={() => navigate("/tenants")}
      />
    </Card>
  );
}
