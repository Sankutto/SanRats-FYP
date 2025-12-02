import React from "react";
import { Card } from "antd";
import PolicyBuilder from "../components/PolicyBuilder";

export default function PolicyBuilderPage() {
  return (
    <div>
      <h1>Create New Policy</h1>
      <Card>
        <PolicyBuilder />
      </Card>
    </div>
  );
}
