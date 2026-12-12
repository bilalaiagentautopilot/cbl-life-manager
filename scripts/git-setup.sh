#!/bin/bash
set -x
cd "$(dirname "$0")/.." || exit 1
export GIT_CONFIG_NOSYSTEM=1
git config user.name "CBL Life Manager" || true
git config user.email "cbl-life-manager@localhost" || true
if [ ! -d .git ]; then git init -b main || exit 1; fi
cat > .gitignore <<'EOF'
node_modules/
dist/
dist-ssr/
*.local
.env
.env.local
.DS_Store
CBL Life Manager/
.freebuff/
*.png
EOF
timeout 60 git status --short | head -n 100
echo "---STATUS DONE---"
