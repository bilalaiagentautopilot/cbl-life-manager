#!/usr/bin/env node
/**
 * Pushes the current branch to GitHub with the REST API, so it does not use
 * `git push` and the credential manager.
 *
 * Use it when `git push` hangs:
 *   GITHUB_TOKEN=<token> node scripts/push-api.mjs "Commit message"
 *
 * The token needs the "repo" permission. The owner, repo and branch come from
 * `git remote -v` and the current branch, so run it inside the repository.
 */
import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'

const token = process.env.GITHUB_TOKEN || process.env.GH_TOKEN
const message = process.argv[2] || 'Update from CBL Life Manager'
const api = 'https://api.github.com'

if (!token) {
  console.error('Set GITHUB_TOKEN first. Example: GITHUB_TOKEN=ghp_xxx node scripts/push-api.mjs "Message"')
  process.exit(1)
}

function git(args) {
  return execFileSync('git', args, { encoding: 'utf8' }).trim()
}

function remote() {
  const url = git(['remote', 'get-url', 'origin'])
  const match = url.match(/github\.com[/:]([^/]+)\/([^/]+?)(?:\.git)?$/)
  if (!match) throw new Error(`Cannot read a GitHub owner and repo from ${url}`)
  return { owner: match[1], repo: match[2] }
}

async function call(path, init = {}) {
  const response = await fetch(`${api}${path}`, {
    ...init,
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/vnd.github+json',
      'X-GitHub-Api-Version': '2022-11-28',
      'Content-Type': 'application/json',
      ...(init.headers ?? {}),
    },
  })
  const text = await response.text()
  const body = text ? JSON.parse(text) : {}
  if (!response.ok) {
    throw new Error(`${init.method ?? 'GET'} ${path} failed: ${response.status} ${body.message ?? text}`)
  }
  return body
}

const { owner, repo } = remote()
const branch = git(['rev-parse', '--abbrev-ref', 'HEAD'])
const files = git(['ls-files', '-z']).split('\0').filter(Boolean)

const tree = []
for (const path of files) {
  if (!existsSync(path)) continue
  const blob = await call(`/repos/${owner}/${repo}/git/blobs`, {
    method: 'POST',
    body: JSON.stringify({ content: readFileSync(path).toString('base64'), encoding: 'base64' }),
  })
  tree.push({ path, mode: '100644', type: 'blob', sha: blob.sha })
}

let parent = ''
try {
  const ref = await call(`/repos/${owner}/${repo}/git/ref/heads/${branch}`)
  parent = ref.object.sha
} catch {
  // The branch is new; the commit becomes the first one.
}

const newTree = await call(`/repos/${owner}/${repo}/git/trees`, {
  method: 'POST',
  body: JSON.stringify({ tree }),
})
const commit = await call(`/repos/${owner}/${repo}/git/commits`, {
  method: 'POST',
  body: JSON.stringify({ message, tree: newTree.sha, parents: parent ? [parent] : [] }),
})

if (parent) {
  await call(`/repos/${owner}/${repo}/git/refs/heads/${branch}`, {
    method: 'PATCH',
    body: JSON.stringify({ sha: commit.sha }),
  })
} else {
  await call(`/repos/${owner}/${repo}/git/refs`, {
    method: 'POST',
    body: JSON.stringify({ ref: `refs/heads/${branch}`, sha: commit.sha }),
  })
}

console.log(`Pushed ${files.length} files to ${owner}/${repo} ${branch}: ${commit.sha}`)
