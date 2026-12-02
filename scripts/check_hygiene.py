#!/usr/bin/env python3
"""Lightweight source hygiene, code-language & rule-sync guard for framework-api.

Works both with `git` installed and in minimal containers (`python:3.12-slim` without `git`).
"""

from __future__ import annotations

import os
import pathlib
import re
import shutil
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]

SUBPROJECT_DIRS = ("template-consumer-api",)

IGNORED_WALK_DIRS = {
    ".git",
    "node_modules",
    "target",
    ".m2",
    ".cache",
}

FORBIDDEN_FILENAME_PATTERNS = (
    re.compile(r"(^|/)config-local(\.properties)?$"),
    re.compile(
        r"(^|/)(?:tmp|temp|scratch|\.scratch|debug|dumps|adhoc|playground|downloads|\.auth|\.mobile-state)/",
        re.IGNORECASE,
    ),
    re.compile(r"(^|/)(?:debug|scratch|tmp|temp|dump|oneoff|adhoc)[_-][^/]+$", re.IGNORECASE),
    re.compile(r"\.dump\.[^/]+$", re.IGNORECASE),
    re.compile(r"\.(p12|keystore|jks|pem|key|har|token|secret)$", re.IGNORECASE),
)

ALLOWED_EXAMPLE_SUFFIX = ".example"

CREDENTIAL_URI_RE = re.compile(
    r"\b(?:https?|wss?|mongodb(?:\+srv)?|postgres(?:ql)?|mysql)://[^/\s:@]+:[^/\s@]+@[^/\s]+",
    re.IGNORECASE,
)
PRIVATE_IP_RE = re.compile(
    r"\b(?:10\.\d{1,3}\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01])\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3})\b"
)
JWT_TOKEN_RE = re.compile(
    r"\beyJ[A-Za-z0-9_-]{15,}\.eyJ[A-Za-z0-9_-]{15,}\.[A-Za-z0-9_-]{15,}\b"
)
PRIVATE_KEY_RE = re.compile(r"-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----")
ENV_SECRET_FALLBACK_RE = re.compile(
    r"""(?:os\.environ\.get\(\s*["'][A-Z0-9_]*(?:PASS(?:WORD)?|SECRET|API_KEY|TOKEN(?!_TTL|_EXP|_TIMEOUT|_URL|_PATH|_ENDPOINT))[A-Z0-9_]*["']\s*,\s*["'](?![\s$<{]|REPLACE_ME|\d+["'])[^"']{3,}["']"""
    r"""|\$\{[A-Z0-9_]*(?:PASS(?:WORD)?|SECRET|API_KEY|TOKEN(?!_TTL|_EXP|_TIMEOUT|_URL|_PATH|_ENDPOINT))[A-Z0-9_]*:-(?![\s$<{$]|REPLACE_ME|\d+\})[^}]{3,}\}"""
    r"""|process\.env\.[A-Z0-9_]*(?:PASS(?:WORD)?|SECRET|API_KEY|TOKEN(?!_TTL|_EXP|_TIMEOUT|_URL|_PATH|_ENDPOINT))[A-Z0-9_]*\s*(?:\|\||\?\?)\s*["'`](?![\s$<{]|REPLACE_ME|\d+["'`])[^"'`]{3,}["'`])"""
)
VIETNAMESE_RE = re.compile(
    r"[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ"
    r"ÀÁẠẢÃÂẦẤẬẨẪĂẰẮẶẲẴÈÉẸẺẼÊỀẾỆỂỄÌÍỊỈĨÒÓỌỎÕÔỒỐỘỔỖƠỜỚỢỞỠÙÚỤỦŨƯỪỨỰỬỮỲÝỴỶỸĐ]"
)
BLOCK_COMMENT_RE = re.compile(r"/\*[\s\S]*?\*/")
LINE_COMMENT_RE = re.compile(r"//[^\n]*")

SKIP_CONTENT_SUFFIXES = {
    ".png",
    ".jpg",
    ".jpeg",
    ".gif",
    ".webp",
    ".ico",
    ".jar",
    ".zip",
    ".lock",
}


def sync_rule_copies() -> None:
    canonical_dir = ROOT / ".agents" / "rules"
    rule_files = sorted(canonical_dir.glob("*.md"))
    skills_dir = ROOT / ".agents" / "skills"
    skill_files = sorted(skills_dir.glob("*/SKILL.md")) if skills_dir.is_dir() else []
    for sub in SUBPROJECT_DIRS:
        dest_dir = ROOT / sub / ".agents" / "rules"
        dest_dir.mkdir(parents=True, exist_ok=True)
        for rule_file in rule_files:
            shutil.copyfile(rule_file, dest_dir / rule_file.name)
        for skill_file in skill_files:
            dest_skill = ROOT / sub / ".agents" / "skills" / skill_file.parent.name / "SKILL.md"
            dest_skill.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(skill_file, dest_skill)


def check_rule_sync() -> list[str]:
    errors: list[str] = []
    canonical_dir = ROOT / ".agents" / "rules"
    for rule_file in sorted(canonical_dir.glob("*.md")):
        expected = rule_file.read_bytes()
        for sub in SUBPROJECT_DIRS:
            copy_path = ROOT / sub / ".agents" / "rules" / rule_file.name
            rel = copy_path.relative_to(ROOT).as_posix()
            if not copy_path.is_file():
                errors.append(
                    f"[rule-sync] Missing {rel} (run `python3 scripts/check_hygiene.py --sync-rules`)"
                )
            elif copy_path.read_bytes() != expected:
                errors.append(
                    f"[rule-sync] {rel} drifted from .agents/rules/{rule_file.name} "
                    "(run `python3 scripts/check_hygiene.py --sync-rules`)"
                )
    skills_dir = ROOT / ".agents" / "skills"
    if skills_dir.is_dir():
        for skill_file in sorted(skills_dir.glob("*/SKILL.md")):
            expected = skill_file.read_bytes()
            skill_name = skill_file.parent.name
            for sub in SUBPROJECT_DIRS:
                copy_path = ROOT / sub / ".agents" / "skills" / skill_name / "SKILL.md"
                rel = copy_path.relative_to(ROOT).as_posix()
                if not copy_path.is_file():
                    errors.append(
                        f"[skill-sync] Missing {rel} (run `python3 scripts/check_hygiene.py --sync-rules`)"
                    )
                elif copy_path.read_bytes() != expected:
                    errors.append(
                        f"[skill-sync] {rel} drifted from .agents/skills/{skill_name}/SKILL.md "
                        "(run `python3 scripts/check_hygiene.py --sync-rules`)"
                    )
    return errors


def strip_comments_preserving_lines(source: str) -> str:
    without_block = BLOCK_COMMENT_RE.sub(
        lambda m: "\n" * m.group(0).count("\n"),
        source,
    )
    return LINE_COMMENT_RE.sub("", without_block)


def list_files_via_walk() -> list[pathlib.Path]:
    collected: list[pathlib.Path] = []
    for current_root, dirs, files in os.walk(ROOT):
        dirs[:] = [d for d in dirs if d not in IGNORED_WALK_DIRS]
        base = pathlib.Path(current_root)
        for name in files:
            if name == ".DS_Store" or name.endswith(".log"):
                continue
            collected.append(base / name)
    return sorted(collected)


def list_candidate_files() -> list[pathlib.Path]:
    if shutil.which("git") and (ROOT / ".git").exists():
        try:
            result = subprocess.run(
                ["git", "-C", str(ROOT), "ls-files", "--cached", "--others", "--exclude-standard"],
                check=True,
                capture_output=True,
                text=True,
            )
            paths: list[pathlib.Path] = []
            for raw in result.stdout.splitlines():
                rel = raw.strip()
                if not rel:
                    continue
                full = ROOT / rel
                if full.is_file():
                    paths.append(full)
            return paths
        except (OSError, subprocess.SubprocessError):
            pass
    return list_files_via_walk()


def main(argv: list[str]) -> int:
    if "--sync-rules" in argv:
        sync_rule_copies()
        print("Synchronized .agents/rules/*.md across template-consumer-api.")

    violations = check_rule_sync()

    for file_path in list_candidate_files():
        rel = file_path.relative_to(ROOT).as_posix()
        if rel == "scripts/check_hygiene.py":
            continue

        if not rel.endswith(ALLOWED_EXAMPLE_SUFFIX):
            for pattern in FORBIDDEN_FILENAME_PATTERNS:
                if pattern.search(rel):
                    violations.append(f"[forbidden-file] {rel}")

        if file_path.suffix.lower() in SKIP_CONTENT_SUFFIXES:
            continue

        is_test_file = "/test/" in f"/{rel}" or rel.endswith("Test.java")

        try:
            text = file_path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue

        for lineno, line in enumerate(text.splitlines(), start=1):
            if not is_test_file and CREDENTIAL_URI_RE.search(line):
                violations.append(f"[credential-uri] {rel}:{lineno}")
            if not rel.endswith(".md") and PRIVATE_IP_RE.search(line):
                violations.append(f"[private-ip] {rel}:{lineno}: {line.strip()}")
            if not is_test_file and not rel.endswith(".md"):
                if JWT_TOKEN_RE.search(line):
                    violations.append(f"[hardcoded-jwt] {rel}:{lineno}")
                if PRIVATE_KEY_RE.search(line):
                    violations.append(f"[private-key] {rel}:{lineno}")
                if ENV_SECRET_FALLBACK_RE.search(line):
                    violations.append(f"[secret-fallback] {rel}:{lineno}: {line.strip()}")

        if not is_test_file and file_path.suffix in (".ts", ".java"):
            code_only = strip_comments_preserving_lines(text)
            for lineno, line in enumerate(code_only.splitlines(), start=1):
                if VIETNAMESE_RE.search(line):
                    violations.append(
                        f"[vietnamese-in-code] {rel}:{lineno} (executable code/strings/logs must be English)"
                    )

    if violations:
        print("Source hygiene check failed:", file=sys.stderr)
        for item in violations:
            print(f"  - {item}", file=sys.stderr)
        return 1

    print("Source hygiene and rule-sync check passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
