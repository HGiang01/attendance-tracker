import { execFileSync } from "node:child_process"
import { copyFileSync, rmSync } from "node:fs"
import { join } from "node:path"

const git = (args, env = {}) =>
  execFileSync("git", ["-c", "core.safecrlf=false", ...args], {
    encoding: "utf8",
    env: { ...process.env, ...env },
  }).trim()

const root = git(["rev-parse", "--show-toplevel"])
const gitDir = git(["rev-parse", "--absolute-git-dir"])
const diffPath = join(gitDir, "review.diff")
const indexPath = join(gitDir, "review-index")

// A temporary index includes untracked files without touching what is staged.
copyFileSync(join(gitDir, "index"), indexPath)
try {
  const env = { GIT_INDEX_FILE: indexPath }
  git(["-C", root, "add", "-A"], env)
  git(["-C", root, "diff", "--cached", "-M", "HEAD", `--output=${diffPath}`], env)
  const files = git(["-C", root, "diff", "--cached", "-M", "HEAD", "--name-status"], env)
  console.log(files ? `${diffPath}\n\n${files}` : "No uncommitted changes. Stop here.")
} finally {
  rmSync(indexPath, { force: true })
}
