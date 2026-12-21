#!/usr/bin/env python3
"""Prepare the weekly Cosmos remediation demo, without merging or deploying anything.

Run with no arguments. The helper performs only the next required step:

* main contains Commons Text -> create a green cleanup PR that removes it and puts the
  hero emoji back to the rocket.
* main is clean -> delete stale cosmos/remediate-* branches, then recreate the
  vulnerability branch and its red evidence PR.

Merge the cleanup PR when it is green, then run the helper again. The vulnerability PR
stays unmerged while Cosmos remediates its branch. Use --status for a read-only check.

The helper uses a temporary worktree. It never edits the current checkout, pushes to main,
marks a PR ready, merges, starts a Harness pipeline, or approves a gate.
"""

from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

REPO = "scarolan/harness-java-demo"
POM_PATH = "app/pom.xml"
FIXTURE_BRANCH = "demo/commons-text-vulnerability"
RESET_BRANCH = "demo/cosmos-reset"
VULNERABLE_VERSION = "1.9"
FIXED_VERSION = "1.10.0"
PROPERTIES_PATH = "app/src/main/resources/demo.properties"
DEFAULT_HERO_EMOJI = "🚀"
ROOT = Path(__file__).resolve().parents[1]

DEPENDENCY = re.compile(
    r"\n        <dependency>\n"
    r"            <groupId>org\.apache\.commons</groupId>\n"
    r"            <artifactId>commons-text</artifactId>\n"
    r"            <version>([^<]+)</version>\n"
    r"        </dependency>"
)
DEPENDENCY_WITH_COMMENT = re.compile(
    r"(?:\n        <!-- Intentional remediation fixture:[\s\S]*?-->)?"
    + DEPENDENCY.pattern
)
SLF4J = """        <dependency>
            <groupId>org.slf4j</groupId>
            <artifactId>slf4j-simple</artifactId>
            <version>${slf4j.version}</version>
        </dependency>"""
FIXTURE = """        <!-- Intentional remediation fixture: CVE-2022-42889, fixed in 1.10.0.
             The app doesn't invoke Commons Text; see TALK_TRACK.md. -->
        <dependency>
            <groupId>org.apache.commons</groupId>
            <artifactId>commons-text</artifactId>
            <version>1.9</version>
        </dependency>
"""


class ResetError(RuntimeError):
    pass


def run(*args: str, cwd: Path = ROOT) -> str:
    result = subprocess.run(
        args, cwd=cwd, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    if result.returncode:
        raise ResetError(
            f"Command failed: {' '.join(args)}\n{result.stderr.strip() or result.stdout.strip()}"
        )
    return result.stdout.strip()


def commons_text_version(pom: str) -> str | None:
    matches = list(DEPENDENCY.finditer(pom))
    if len(matches) > 1:
        raise ResetError("app/pom.xml has more than one Commons Text dependency")
    return matches[0].group(1) if matches else None


def remove_commons_text(pom: str) -> str:
    updated, count = DEPENDENCY_WITH_COMMENT.subn("", pom, count=1)
    if count != 1 or commons_text_version(updated) is not None:
        raise ResetError("Could not remove exactly one Commons Text dependency block")
    return updated


def add_commons_text(pom: str) -> str:
    if commons_text_version(pom) is not None:
        raise ResetError("The baseline already contains Commons Text")
    if pom.count(SLF4J) != 1:
        raise ResetError("Could not find the SLF4J insertion point in app/pom.xml")
    return pom.replace(SLF4J, FIXTURE + SLF4J, 1)


def open_prs() -> list[dict]:
    output = run(
        "gh", "pr", "list", "--repo", REPO, "--state", "open", "--limit", "100",
        "--json", "number,title,url,baseRefName,headRefName,isDraft,mergeStateStatus",
    )
    return json.loads(output)


def next_action(main_version: str | None, prs: list[dict]) -> tuple[str, dict | None]:
    for pr in prs:
        if pr["baseRefName"] == FIXTURE_BRANCH:
            return "remediation", pr
    for pr in prs:
        if pr["headRefName"] == FIXTURE_BRANCH:
            return "fixture", pr
    for pr in prs:
        if pr["headRefName"] == RESET_BRANCH:
            return "cleanup", pr
    return ("create-cleanup" if main_version else "create-fixture"), None


def remote_branch_sha(branch: str) -> str | None:
    output = run("git", "ls-remote", "--heads", "origin", branch)
    return output.split()[0] if output else None


def remote_pom(branch: str) -> str:
    run("git", "fetch", "origin", f"+refs/heads/{branch}:refs/remotes/origin/{branch}")
    return run("git", "show", f"origin/{branch}:{POM_PATH}")


def prune_remediation_branches(prs: list[dict]) -> list[str]:
    """Delete old cosmos/remediate-* branches so this week's Remediator starts clean."""
    in_use = {pr["headRefName"] for pr in prs}
    output = run("git", "ls-remote", "--heads", "origin", "cosmos/remediate-*")
    stale = [
        line.split()[1].removeprefix("refs/heads/")
        for line in output.splitlines()
        if line.strip()
    ]
    stale = [branch for branch in stale if branch not in in_use]
    for branch in stale:
        run("git", "push", "origin", "--delete", branch)
    return stale


def reset_hero_emoji(properties: str) -> str:
    """Put demo.heroEmoji back to the rocket, so every week's Cosmos prompt is the same."""
    line = f"demo.heroEmoji={DEFAULT_HERO_EMOJI}"
    if re.search(r"^demo\.heroEmoji=", properties, flags=re.M):
        return re.sub(r"^demo\.heroEmoji=.*$", line, properties, flags=re.M)
    return properties.rstrip("\n") + ("\n" if properties.strip() else "") + line + "\n"


def publish_pr(kind: str) -> str:
    branch = RESET_BRANCH if kind == "create-cleanup" else FIXTURE_BRANCH
    old_sha = remote_branch_sha(branch)
    temp_branch = f"reset-helper-{os.getpid()}"
    worktree = Path(tempfile.mkdtemp(prefix="cosmos-reset-"))
    try:
        run("git", "worktree", "add", "--detach", str(worktree), "origin/main")
        run("git", "switch", "-c", temp_branch, cwd=worktree)
        pom_file = worktree / POM_PATH
        original = pom_file.read_text()
        if kind == "create-cleanup":
            updated = remove_commons_text(original)
            title = "Reset the Cosmos remediation fixture"
            commit = "Remove the completed Commons Text remediation fixture"
            body = f"""## Weekly Cosmos demo reset

Removes the Commons Text dependency after a completed demo and puts `demo.heroEmoji` back
to {DEFAULT_HERO_EMOJI}, restoring the clean baseline for the next run. No application source changes.

Expected: Harness checks are green. Merge this PR, then run
`scripts/reset-cosmos-demo.py` again to create the next vulnerability PR.
The merge starts the normal main pipeline, but production approval is not needed for reset.
"""
        else:
            updated = add_commons_text(original)
            title = "Demo fixture: Commons Text (merge after Cosmos remediation)"
            commit = "Add the Commons Text vulnerability fixture on a demo branch"
            body = f"""## Intentional before state

Adds `org.apache.commons:commons-text:{VULNERABLE_VERSION}` for
CVE-2022-42889 / GHSA-599f-7c49-w659. The fixed version is {FIXED_VERSION}.
The application does not invoke Commons Text.

Expected: Aqua Trivy fails on the Critical finding. **Do not merge this red PR.**

Start a new Java Vulnerability Remediator session with `TALK_TRACK.md`. Cosmos opens a
separate draft remediation PR targeting `{FIXTURE_BRANCH}`. After that green PR merges,
this PR contains {FIXED_VERSION} and must go green before it is merged to main.
"""
        pom_file.write_text(updated)
        if kind == "create-cleanup":
            properties_file = worktree / PROPERTIES_PATH
            properties_file.write_text(reset_hero_emoji(properties_file.read_text(encoding="utf-8")), encoding="utf-8")
            run("git", "add", PROPERTIES_PATH, cwd=worktree)
        run("git", "diff", "--check", cwd=worktree)
        run("git", "add", POM_PATH, cwd=worktree)
        run("git", "commit", "-m", commit, cwd=worktree)
        ref = f"refs/heads/{branch}"
        push = ["git", "push", "origin", f"HEAD:{ref}"]
        if old_sha:
            # Replace only the fixture/reset branch we just read, never a moved branch.
            push.append(f"--force-with-lease={ref}:{old_sha}")
        run(*push, cwd=worktree)
        return run(
            "gh", "pr", "create", "--repo", REPO, "--base", "main", "--head", branch,
            "--title", title, "--body", body, cwd=worktree,
        )
    finally:
        if worktree.exists():
            run("git", "worktree", "remove", "--force", str(worktree))
        subprocess.run(
            ["git", "branch", "-D", temp_branch], cwd=ROOT,
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )


def describe(action: str, pr: dict | None, fixture_version: str | None) -> str:
    if action == "remediation":
        return (
            f"Remediation PR #{pr['number']} is open: {pr['url']}\n"
            "Finish and merge it into the fixture branch before resetting."
        )
    if action == "fixture":
        if fixture_version == VULNERABLE_VERSION:
            return (
                f"READY: vulnerability PR #{pr['number']} is open: {pr['url']}\n"
                "Its red Trivy result is the evidence. Keep it unmerged and start a fresh Cosmos session."
            )
        return (
            f"Fixture PR #{pr['number']} contains Commons Text {fixture_version}: {pr['url']}\n"
            "This is already remediated. Wait for green checks and merge it to main; don't reset it."
        )
    if action == "cleanup":
        return (
            f"Cleanup PR #{pr['number']} is open: {pr['url']}\n"
            "Merge it when green, then run this helper again to create the vulnerability fixture."
        )
    if action == "create-cleanup":
        return "Run without --status to create the green cleanup PR. Merge it, then rerun this helper."
    return "Run without --status to create the fresh vulnerability branch and its evidence PR."


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--status", action="store_true", help="read-only; create no branch or PR")
    args = parser.parse_args()

    run("git", "fetch", "origin", "main")
    main_version = commons_text_version(run("git", "show", f"origin/main:{POM_PATH}"))
    prs = open_prs()
    action, pr = next_action(main_version, prs)
    fixture_version = None
    if action == "fixture":
        fixture_version = commons_text_version(remote_pom(FIXTURE_BRANCH))

    print(f"Main Commons Text: {main_version or 'absent (clean baseline)'}")
    if args.status:
        print(describe(action, pr, fixture_version))
        return 0
    if action.startswith("create-"):
        if action == "create-fixture":
            for branch in prune_remediation_branches(prs):
                print(f"Deleted stale remediation branch: {branch}")
        url = publish_pr(action)
        print(f"Created: {url}")
        if action == "create-cleanup":
            print("Merge this cleanup PR when green, then run this helper again.")
        else:
            print("Fixture ready. Keep the red PR unmerged and start a fresh Cosmos session.")
        return 0
    print(describe(action, pr, fixture_version))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except ResetError as error:
        print(f"reset-cosmos-demo: {error}", file=sys.stderr)
        sys.exit(1)
