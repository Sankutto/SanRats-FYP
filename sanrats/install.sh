#!/bin/bash

echo "🚀 Installing SanRats HRM Dependencies..."
echo "=========================================="

# Install root dependencies
echo ""
echo "📦 Installing root dependencies..."
npm install concurrently || echo "⚠️  Warning: Failed to install root dependencies"

# Install shell
echo ""
echo "🏠 Installing shell application..."
cd packages/shell && npm install --legacy-peer-deps && cd ../.. || echo "⚠️  Warning: Failed to install shell"

# Install remotes
for remote in remote-tech-onboarding remote-healthcare-license remote-tech-commission remote-manufacturing-leave remote-tech-project-approval; do
  echo ""
  echo "📱 Installing $remote..."
  cd packages/$remote && npm install --legacy-peer-deps && cd ../.. || echo "⚠️  Warning: Failed to install $remote"
done

echo ""
echo "=========================================="
echo "✅ Installation complete!"
echo ""
echo "To start the application, run:"
echo "  npm run dev"
echo ""
echo "Or start applications individually:"
echo "  npm run dev:shell"
echo "  npm run dev:tech-onboarding"
echo "  etc..."
echo ""
