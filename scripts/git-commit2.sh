#!/bin/bash
set -x
cd "$(dirname "$0")/.." || exit 1
export GIT_CONFIG_NOSYSTEM=1
git add src/lib/folderLock.ts src/pages/Documents.tsx src/pages/Self.tsx src/pages/Settings.tsx src/android.css scripts/git-commit2.sh
cat > /tmp/cbl-commit-msg2.txt <<'EOF'
Hide locked folder counts everywhere and fix mobile overflow

- Locked folder file counts hidden in Documents chips, Manage and
  Move sheets, and in total counts on My Self and Settings
- Counting helpers shared in folderLock.ts; totals use visible files only
- Card and row can shrink on small screens, so Settings no longer
  overflows sideways on mobile
- Folder stays locked after reload; wrong and correct PIN tested
  in the browser, then test data cleaned
EOF
git commit -F /tmp/cbl-commit-msg2.txt
echo "COMMIT_EXIT:$?"
git log --oneline -3
git status --short
