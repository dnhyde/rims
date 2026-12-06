"""Docs macros, loaded by the Zensical macros extension (enabled in zensical.toml)."""

import re
from pathlib import Path

# zensical.toml sits in docs/, so the repository root is one level up.
REPO_ROOT = Path(__file__).resolve().parent.parent


def define_env(env):
    repo_url = (env.conf.get("repo_url") or "").rstrip("/")
    # Link to the latest code on main. Line ranges are computed when the docs are
    # built, so they match main as of the last docs build.
    ref = "main"

    @env.macro
    def source(path: str, *regions: str) -> str:
        """Link to a repository file (path from the repo root), highlighting snippet regions."""
        if not repo_url:
            raise ValueError("source(): set repo_url in zensical.toml")
        lines = (REPO_ROOT / path).read_text(encoding="utf-8").splitlines()
        anchor = ""
        if regions:
            first = min(_marker_line(lines, path, "start", r) for r in regions) + 1
            last = max(_marker_line(lines, path, "end", r) for r in regions) - 1
            anchor = f"#L{first}-L{last}"
        url = f"{repo_url}/blob/{ref}/{path}{anchor}"
        # Leading blank line: keeps the link out of the code block's paragraph
        # when the macro sits on the line right after the closing fence.
        return f"\n[:fontawesome-brands-github: View on GitHub]({url})\n{{ .snippet-source }}"


def _marker_line(lines: list[str], path: str, kind: str, region: str) -> int:
    """1-based line number of a `--8<-- [start:region]` or `[end:region]` marker."""
    marker = re.compile(rf"-+8<-+[ \t]+\[[ \t]*{kind}[ \t]*:[ \t]*{re.escape(region)}[ \t]*\]")
    for number, line in enumerate(lines, start=1):
        if marker.search(line):
            return number
    raise ValueError(f"source(): no '--8<-- [{kind}:{region}]' marker in {path}")
