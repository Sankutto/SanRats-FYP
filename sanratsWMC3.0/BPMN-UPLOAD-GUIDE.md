# BPMN Upload Feature - Frontend Integration Guide

## Overview

The BPMN upload feature has been successfully integrated with the React frontend UI. Users can now upload BPMN workflow definitions through a user-friendly interface.

## What's New

### 1. **Updated DeployBPMN Page** (`frontend-ui/src/pages/DeployBPMN.jsx`)

- **Two Upload Methods**:

  - **Tab 1: Upload File** - Select and upload .bpmn, .bpmn20.xml, or .xml files
  - **Tab 2: Paste XML** - Paste BPMN 2.0 XML directly into a text editor

- **Features**:
  - File validation (accepts .bpmn, .bpmn20.xml, .xml)
  - Real-time deployment feedback
  - Detailed deployment result display
  - Example BPMN template (click "Paste Example")
  - Support for all BPMN elements (start/end events, user/service tasks, gateways, etc.)

### 2. **Updated Workflow Service** (`frontend-ui/src/services/workflowService.js`)

- Added `uploadBpmnFile(file, tenantId, deployedBy)` - Upload BPMN file
- Added `uploadBpmnXml(bpmnXml, tenantId, deployedBy)` - Upload BPMN XML string
- Both methods call the custom engine at `http://localhost:8081`

### 3. **Configuration Update** (`frontend-ui/.env`)

- Changed API base URL from `http://localhost:8080` to `http://localhost:8081`
- Frontend now connects to the custom workflow engine

## How to Use

### Method 1: Upload BPMN File

1. **Start the Frontend**:

   ```bash
   cd frontend-ui
   npm run dev
   ```

2. **Navigate to Deploy Page**:

   - Open browser: `http://localhost:5173/deploy`
   - Login with your credentials

3. **Upload File**:

   - Click "Upload File" tab
   - Click "Choose BPMN File"
   - Select a .bpmn or .xml file (e.g., `sample-bpmn/simple-approval.bpmn20.xml`)
   - Click "Upload & Deploy"

4. **View Results**:
   - Success message displays deployment details
   - Note the Process Key for starting instances

### Method 2: Paste BPMN XML

1. **Navigate to Deploy Page** (same as above)

2. **Use Paste XML Tab**:

   - Click "Paste XML" tab
   - Click "Paste Example" to load a sample workflow
   - OR paste your own BPMN 2.0 XML

3. **Deploy**:
   - Click "Deploy Process"
   - View deployment results

## Deployment Response

When you deploy a BPMN, you'll see:

```json
{
  "processDefinitionId": "uuid",
  "processKey": "simpleApproval",
  "processName": "Simple Approval Workflow",
  "version": 1,
  "tenantId": "your-tenant-id",
  "message": "BPMN deployed successfully"
}
```

## Supported BPMN Elements

✅ **Events**:

- Start Event
- End Event
- Intermediate Catch Event

✅ **Tasks**:

- User Task
- Service Task
- Receive Task

✅ **Gateways**:

- Exclusive Gateway (with conditions)

✅ **Flows**:

- Sequence Flow (with/without conditions)

## Sample BPMN Workflow

A sample workflow is available at: `sample-bpmn/simple-approval.bpmn20.xml`

**Process**: Simple Approval Workflow

- Start → Review Request (user task) → Approved? (gateway) → Approved/Rejected end events
- Uses conditional expressions: `${approved == true}` and `${approved == false}`

## API Endpoints (Backend)

The frontend calls these custom engine endpoints:

1. **Upload File**: `POST /api/bpmn/deploy?tenantId={tenantId}&deployedBy={user}`

   - Content-Type: multipart/form-data
   - Accepts: .bpmn, .bpmn20.xml, .xml files

2. **Upload XML**: `POST /api/bpmn/deploy/xml?tenantId={tenantId}&deployedBy={user}`
   - Content-Type: application/xml
   - Body: Raw BPMN 2.0 XML string

## Testing the Integration

### Quick Test:

1. **Start Engine** (if not running):

   ```bash
   cd engine-service
   mvn spring-boot:run
   ```

2. **Start Frontend**:

   ```bash
   cd frontend-ui
   npm run dev
   ```

3. **Test Upload**:

   - Go to http://localhost:5173/deploy
   - Upload `sample-bpmn/simple-approval.bpmn20.xml`
   - Verify deployment success

4. **Start Workflow Instance**:
   ```bash
   curl -X POST http://localhost:8081/api/workflow/start \
     -H "Content-Type: application/json" \
     -d '{
       "processKey": "simpleApproval",
       "tenantId": "your-tenant-id",
       "businessKey": "TEST-001",
       "variables": {
         "requester": "John Doe",
         "amount": 5000,
         "approved": true
       }
     }'
   ```

## Troubleshooting

**Issue**: Frontend can't connect to backend

- **Solution**: Verify engine is running on port 8081
- Check: `curl http://localhost:8081/actuator/health`

**Issue**: BPMN deployment fails

- **Solution**: Check BPMN XML is valid BPMN 2.0 format
- Ensure all required elements are present (startEvent, process id, etc.)

**Issue**: File upload shows error

- **Solution**: Verify file extension is .bpmn, .bpmn20.xml, or .xml
- Check file size is reasonable (< 5MB recommended)

## Next Steps

1. ✅ BPMN upload UI integrated
2. 🔄 Test with complex workflows
3. 🔄 Add process instance monitoring
4. 🔄 Add task completion UI
5. 🔄 Add process history viewer

## Architecture

```
┌─────────────────┐
│  React Frontend │ (localhost:5173)
│  DeployBPMN.jsx │
└────────┬────────┘
         │ HTTP POST
         │ /api/bpmn/deploy
         ▼
┌─────────────────┐
│ Custom Engine   │ (localhost:8081)
│ BpmnController  │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│   BpmnParser    │
│ Parse BPMN XML  │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│   PostgreSQL    │
│ Store Workflow  │
└─────────────────┘
```

## Summary

The BPMN upload feature is now fully integrated with the frontend UI:

- ✅ Two upload methods (file + paste XML)
- ✅ User-friendly tabbed interface
- ✅ Real-time deployment feedback
- ✅ Detailed result display
- ✅ Example template included
- ✅ Connected to custom engine (port 8081)
- ✅ Sample workflow provided
