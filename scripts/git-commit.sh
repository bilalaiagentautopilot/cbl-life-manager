#!/bin/bash
set -x
cd "$(dirname "$0")/.." || exit 1
export GIT_CONFIG_NOSYSTEM=1
git add .env.example .github .gitignore README.md REVIEW.md index.html package-lock.json package.json public scripts src tsconfig.app.json tsconfig.json tsconfig.node.json vite.config.ts
git status --short | head -n 100
cat > /tmp/cbl-commit-msg.txt <<'EOF'
Save CBL Life Manager PWA: all features, tests and fixes

- Tasks board/subtasks/bulk, Events extras, habit groups, Tour
- Expense tracker, Documents OCR/ZIP/folder PIN, Share target, Spaces
- Desktop tables (Khata, Statement, Report) with mobile lists kept
- Locked folder files hidden in All view, Search and File Manager
- Reload locks folders again; PIN flow verified in browser
- GitHub Pages workflow, review fixes and cleanup
EOF
git commit -F /tmp/cbl-commit-msg.txt
echo "COMMIT_EXIT:$?"
git log --oneline -1
git status --short
