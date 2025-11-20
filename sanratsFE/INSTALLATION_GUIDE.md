# Installation Guide

## ⚠️ Important: Dependency Installation

Due to the monorepo structure with shared packages, you'll need to install dependencies in a specific order.

## Option 1: Using pnpm (Recommended)

### Install pnpm
```bash
# On macOS
sudo npm install -g pnpm

# On Linux
sudo npm install -g pnpm

# On Windows (as Administrator)
npm install -g pnpm
```

### Install All Dependencies
```bash
# From the sanrats directory
pnpm install
```

## Option 2: Using npm (Manual Installation)

Since npm workspaces requires modifying package.json files, here's the manual installation approach:

### Step 1: Install Shared Packages
```bash
# No dependencies needed for shared/types

# Install shared/utils dependencies
cd shared/utils
npm install
cd ../..
```

### Step 2: Install Shell Dependencies
```bash
cd packages/shell
npm install --legacy-peer-deps
cd ../..
```

### Step 3: Install Remote Packages
```bash
# Install each remote
cd packages/remote-tech-onboarding
npm install --legacy-peer-deps
cd ../..

cd packages/remote-healthcare-license
npm install --legacy-peer-deps
cd ../..

cd packages/remote-tech-commission
npm install --legacy-peer-deps
cd ../..

cd packages/remote-manufacturing-leave
npm install --legacy-peer-deps
cd ../..

cd packages/remote-tech-project-approval
npm install --legacy-peer-deps
cd ../..
```

### Step 4: Install Root Dependencies
```bash
npm install concurrently
```

## Starting the Application

### Option 1: Start All Apps Together
```bash
# From the sanrats directory
npm run dev
```

### Option 2: Start Each App Individually

Open 6 terminal windows/tabs and run:

**Terminal 1 - Shell Application:**
```bash
cd packages/shell
npm run dev
```

**Terminal 2 - Tech Onboarding:**
```bash
cd packages/remote-tech-onboarding
npm run dev
```

**Terminal 3 - Healthcare License:**
```bash
cd packages/remote-healthcare-license
npm run dev
```

**Terminal 4 - Tech Commission:**
```bash
cd packages/remote-tech-commission
npm run dev
```

**Terminal 5 - Manufacturing Leave:**
```bash
cd packages/remote-manufacturing-leave
npm run dev
```

**Terminal 6 - Tech Project Approval:**
```bash
cd packages/remote-tech-project-approval
npm run dev
```

## Verifying Installation

Once all applications are running, you should see:

- Shell: http://localhost:3000
- Remote 1: http://localhost:3001/remoteEntry.js
- Remote 2: http://localhost:3002/remoteEntry.js
- Remote 3: http://localhost:3003/remoteEntry.js
- Remote 4: http://localhost:3004/remoteEntry.js
- Remote 5: http://localhost:3005/remoteEntry.js

Visit http://localhost:3000 and you should see the login page.

## Troubleshooting

### Error: "Cannot find module '@sanrats/types'"

**Solution:** Make sure shared packages are properly linked. If using npm:

```bash
# From shell directory
npm link ../../shared/types
npm link ../../shared/utils

# Repeat for each remote package
```

### Error: "peer dependency" warnings

**Solution:** This is expected. Lucide React doesn't officially support React 19 yet, but it works fine. Use `--legacy-peer-deps` flag.

### Error: "Port already in use"

**Solution:** Kill the process using the port:

```bash
# Find process on port 3000 (or any other port)
lsof -ti:3000

# Kill it
kill -9 $(lsof -ti:3000)
```

### Error: "Module not found: webpack/container"

**Solution:** Make sure webpack is installed in the package:

```bash
cd packages/shell  # or whichever package has the error
npm install webpack@^5.90.0 --save-dev --legacy-peer-deps
```

## Clean Install

If you encounter persistent issues:

```bash
# Remove all node_modules and package-lock.json files
find . -name "node_modules" -type d -exec rm -rf {} +
find . -name "package-lock.json" -delete

# Then reinstall following the steps above
```

## Quick Start Script

For convenience, here's a bash script to install everything:

```bash
#!/bin/bash

echo "Installing SanRats HRM Dependencies..."

# Install root dependencies
echo "Installing root dependencies..."
npm install concurrently

# Install shell
echo "Installing shell..."
cd packages/shell && npm install --legacy-peer-deps && cd ../..

# Install remotes
for remote in remote-tech-onboarding remote-healthcare-license remote-tech-commission remote-manufacturing-leave remote-tech-project-approval; do
  echo "Installing $remote..."
  cd packages/$remote && npm install --legacy-peer-deps && cd ../..
done

echo "Installation complete!"
echo "Run 'npm run dev' to start all applications"
```

Save this as `install.sh`, make it executable (`chmod +x install.sh`), and run it (`./install.sh`).
