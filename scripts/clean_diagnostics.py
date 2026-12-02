"""Safe diagnostic cleanup for closed smoke sessions, aged gzipped logs, and old live reports."""

from __future__ import annotations

import argparse
import json
import shutil
import sys
import time
from pathlib import Path
from typing import Any

_PROTECTED_DIAGNOSTIC_NAMES = frozenset({
    ".tmp",
    "isolated-gametest-server",
    "live-reports",
    "structure-visual-client",
    "structures",
    "worldgen-audit-latest.json",
})


def _dir_size_bytes(path: Path) -> int:
    total = 0
    try:
        for child in path.rglob("*"):
            if child.is_file():
                try:
                    total += child.stat().st_size
                except OSError:
                    pass
    except OSError:
        pass
    return total


def cleanup_diagnostics_artifacts(
    repo_root: Path,
    *,
    dry_run: bool = True,
    keep_days: int = 7,
    keep_latest_reports: int = 10,
    active_session_ids: set[str] | None = None,
    max_candidates_returned: int = 50,
) -> dict[str, Any]:
    """Identify and optionally remove disposable diagnostic files while preserving protected baselines."""
    active_ids = set(active_session_ids or ())
    days = max(0, int(keep_days))
    keep_reports = max(0, int(keep_latest_reports))
    cutoff_epoch = time.time() - (days * 86400)

    diag_root = repo_root / "artifacts" / "diagnostics"
    logs_root = repo_root / "logs"
    reports_root = diag_root / "live-reports"

    candidates: list[dict[str, Any]] = []
    skipped_active: list[str] = []

    if diag_root.is_dir():
        for entry in sorted(diag_root.iterdir()):
            if entry.name in _PROTECTED_DIAGNOSTIC_NAMES:
                continue
            if entry.is_dir() and entry.name.startswith("live-smoke-"):
                sid = entry.name[len("live-smoke-"):]
                if sid in active_ids:
                    skipped_active.append(entry.relative_to(repo_root).as_posix())
                    continue
                candidates.append(
                    {
                        "category": "closed_smoke_session",
                        "path": entry.relative_to(repo_root).as_posix(),
                        "is_dir": True,
                        "size_bytes": _dir_size_bytes(entry),
                    }
                )

    if logs_root.is_dir():
        for log_gz in sorted(logs_root.glob("*.log.gz")):
            if not log_gz.is_file():
                continue
            try:
                st = log_gz.stat()
            except OSError:
                continue
            if days == 0 or st.st_mtime < cutoff_epoch:
                candidates.append(
                    {
                        "category": "aged_log_gz",
                        "path": log_gz.relative_to(repo_root).as_posix(),
                        "is_dir": False,
                        "size_bytes": st.st_size,
                    }
                )

    if reports_root.is_dir():
        report_files: list[tuple[float, Path, int]] = []
        for rpt in reports_root.glob("*.json"):
            if not rpt.is_file() or rpt.name == "live-report-latest.json":
                continue
            try:
                st = rpt.stat()
            except OSError:
                continue
            report_files.append((st.st_mtime, rpt, st.st_size))
        report_files.sort(key=lambda item: item[0], reverse=True)
        for _, rpt, size in report_files[keep_reports:]:
            candidates.append(
                {
                    "category": "aged_live_report",
                    "path": rpt.relative_to(repo_root).as_posix(),
                    "is_dir": False,
                    "size_bytes": size,
                }
            )

    deleted_count = 0
    reclaimed_bytes = 0
    errors: list[str] = []

    for item in candidates:
        size = int(item["size_bytes"])
        if dry_run:
            reclaimed_bytes += size
            continue
        target = repo_root / item["path"]
        try:
            if item["is_dir"]:
                shutil.rmtree(target)
            else:
                target.unlink(missing_ok=True)
            deleted_count += 1
            reclaimed_bytes += size
        except OSError as exc:
            errors.append(f"{item['path']}: {exc}")

    return {
        "ok": len(errors) == 0,
        "dry_run": dry_run,
        "keep_days": days,
        "keep_latest_reports": keep_reports,
        "protected": sorted(_PROTECTED_DIAGNOSTIC_NAMES),
        "skipped_active": skipped_active,
        "candidates_count": len(candidates),
        "deleted_count": deleted_count,
        "reclaimed_bytes": reclaimed_bytes,
        "reclaimed_mb": round(reclaimed_bytes / (1024 * 1024), 2),
        "candidates": [
            {"category": c["category"], "path": c["path"], "size_bytes": c["size_bytes"]}
            for c in candidates[:max_candidates_returned]
        ],
        "errors": errors,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Clean closed Mycelial Mind smoke sessions, aged .log.gz, and old live reports.")
    parser.add_argument("--apply", action="store_true", help="Actually delete candidate files (default is dry-run).")
    parser.add_argument("--keep-days", type=int, default=7, help="Retention window in days for logs/*.log.gz (default: 7).")
    parser.add_argument("--keep-latest-reports", type=int, default=10, help="Newest live-reports JSON files to retain (default: 10).")
    parser.add_argument("--json", action="store_true", help="Emit JSON output.")
    args = parser.parse_args(argv)

    repo_root = Path(__file__).resolve().parents[1]
    res = cleanup_diagnostics_artifacts(
        repo_root,
        dry_run=not args.apply,
        keep_days=args.keep_days,
        keep_latest_reports=args.keep_latest_reports,
    )
    if args.json:
        print(json.dumps(res, indent=2, ensure_ascii=False))
    else:
        mode = "DRY-RUN" if res["dry_run"] else "APPLIED"
        print(
            f"{mode}: candidates={res['candidates_count']}, deleted={res['deleted_count']}, "
            f"reclaimed={res['reclaimed_mb']} MB, errors={len(res['errors'])}"
        )
    return 0 if res["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())
