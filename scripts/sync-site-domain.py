#!/usr/bin/env python3
"""Synchronize the static website's domain-dependent metadata and files.

Change only web/site-config.json when the production domain changes, then run
this script before deploying. The GitHub Actions deployment workflow runs it
automatically as well.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tempfile
import zipfile
from pathlib import Path
from urllib.parse import urlsplit

REPO_ROOT = Path(__file__).resolve().parents[1]
WEB_ROOT = REPO_ROOT / "web"
CONFIG_PATH = WEB_ROOT / "site-config.json"

# Each source HTML file maps to the public, clean URL for its page.
PAGE_ROUTES = {
    "index.html": "/",
    "features/index.html": "/features/",
    "features.html": "/features/",
    "screenshots/index.html": "/screenshots/",
    "screenshots.html": "/screenshots/",
    "about/index.html": "/about/",
    "about.html": "/about/",
    "press/index.html": "/press/",
    "privacy-policy/index.html": "/privacy-policy/",
    "privacy-policy.html": "/privacy-policy/",
}
SITEMAP_ROUTES = (
    "/",
    "/features/",
    "/screenshots/",
    "/about/",
    "/press/",
    "/privacy-policy/",
)


def load_site_url() -> str:
    try:
        config = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"Could not read {CONFIG_PATH}: {exc}") from exc

    site_url = config.get("site_url") if isinstance(config, dict) else None
    if not isinstance(site_url, str) or not site_url.strip():
        raise ValueError('site-config.json must contain a non-empty "site_url" string')

    site_url = site_url.strip().rstrip("/")
    parsed = urlsplit(site_url)
    if (
        parsed.scheme != "https"
        or not parsed.netloc
        or parsed.username is not None
        or parsed.password is not None
        or parsed.path not in ("", "/")
        or parsed.query
        or parsed.fragment
    ):
        raise ValueError(
            'site_url must be an HTTPS origin only, for example '
            '"https://example.com" (no path, query, or fragment)'
        )
    return site_url


def set_attribute(tag: str, attribute: str, value: str) -> str:
    pattern = re.compile(rf'(\b{re.escape(attribute)}\s*=\s*)(["\']).*?\2', re.IGNORECASE)
    replacement = rf'\g<1>"{value}"'
    updated, count = pattern.subn(replacement, tag, count=1)
    if count:
        return updated
    return tag[:-1] + f' {attribute}="{value}">'


def upsert_canonical(html: str, page_url: str, path: Path) -> str:
    pattern = re.compile(
        r'<link\b(?=[^>]*\brel\s*=\s*(["\'])canonical\1)[^>]*>',
        re.IGNORECASE,
    )
    matches = list(pattern.finditer(html))
    if len(matches) > 1:
        raise ValueError(f"Multiple canonical tags found in {path}")
    if matches:
        tag = set_attribute(matches[0].group(0), "href", page_url)
        return html[: matches[0].start()] + tag + html[matches[0].end() :]

    if re.search(r"</head\s*>", html, re.IGNORECASE) is None:
        raise ValueError(f"No closing head tag found in {path}")
    return re.sub(
        r"</head\s*>",
        f'  <link rel="canonical" href="{page_url}">\n</head>',
        html,
        count=1,
        flags=re.IGNORECASE,
    )


def upsert_og_url(html: str, page_url: str, path: Path) -> str:
    pattern = re.compile(
        r'<meta\b(?=[^>]*\bproperty\s*=\s*(["\'])og:url\1)[^>]*>',
        re.IGNORECASE,
    )
    matches = list(pattern.finditer(html))
    if len(matches) > 1:
        raise ValueError(f"Multiple og:url tags found in {path}")
    if matches:
        tag = set_attribute(matches[0].group(0), "content", page_url)
        return html[: matches[0].start()] + tag + html[matches[0].end() :]

    # Add og:url only on pages that already use Open Graph metadata.
    og_type = re.search(
        r'<meta\b(?=[^>]*\bproperty\s*=\s*(["\'])og:type\1)[^>]*>',
        html,
        re.IGNORECASE,
    )
    if og_type:
        insertion = f'\n  <meta property="og:url" content="{page_url}">'
        return html[: og_type.end()] + insertion + html[og_type.end() :]
    return html


def sync_html(site_url: str, check: bool) -> list[str]:
    changed: list[str] = []
    for relative_path, route in PAGE_ROUTES.items():
        path = WEB_ROOT / relative_path
        if not path.is_file():
            raise ValueError(f"Expected website page is missing: {path}")
        original = path.read_text(encoding="utf-8")
        page_url = f"{site_url}{route}"
        updated = upsert_canonical(original, page_url, path)
        updated = upsert_og_url(updated, page_url, path)
        if updated != original:
            changed.append(relative_path)
            if not check:
                path.write_text(updated, encoding="utf-8", newline="")
    return changed


def expected_sitemap(site_url: str) -> str:
    entries = "".join(
        f"  <url>\n    <loc>{site_url}{route}</loc>\n  </url>\n"
        for route in SITEMAP_ROUTES
    )
    return (
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
        f"{entries}"
        "</urlset>\n"
    )


def expected_robots(site_url: str) -> str:
    return f"User-agent: *\nAllow: /\n\nSitemap: {site_url}/sitemap.xml\n"


def sync_text_file(path: Path, expected: str, check: bool) -> bool:
    current = path.read_text(encoding="utf-8") if path.exists() else None
    if current == expected:
        return False
    if not check:
        path.write_text(expected, encoding="utf-8", newline="")
    return True


def update_press_readme_text(content: str, site_url: str) -> str:
    pattern = re.compile(r"(?m)^(- Website:\s*).*$")
    updated, count = pattern.subn(lambda match: f"{match.group(1)}{site_url}/", content)
    if count != 1:
        raise ValueError("Expected exactly one '- Website:' entry in the press README")
    return updated


def sync_press_page(site_url: str, check: bool) -> list[str]:
    path = WEB_ROOT / "press/index.html"
    original = path.read_text(encoding="utf-8")
    pattern = re.compile(
        r'<a\b(?=[^>]*\bdata-site-domain\s*=\s*(["\'])true\1)[^>]*>.*?</a>',
        re.IGNORECASE | re.DOTALL,
    )
    matches = list(pattern.finditer(original))
    if len(matches) != 1:
        raise ValueError("Expected exactly one data-site-domain link in the press page")
    tag = set_attribute(matches[0].group(0), "href", f"{site_url}/")
    tag = re.sub(r">.*?</a>$", f">{urlsplit(site_url).netloc}</a>", tag, flags=re.IGNORECASE | re.DOTALL)
    updated = original[: matches[0].start()] + tag + original[matches[0].end() :]
    if updated == original:
        return []
    if not check:
        path.write_text(updated, encoding="utf-8", newline="")
    return ["press/index.html"]


def sync_press_readme(site_url: str, check: bool) -> list[str]:
    changed: list[str] = []
    readme_path = WEB_ROOT / "assets/press/README.txt"
    original = readme_path.read_text(encoding="utf-8")
    updated = update_press_readme_text(original, site_url)
    if updated != original:
        changed.append("assets/press/README.txt")
        if not check:
            readme_path.write_text(updated, encoding="utf-8", newline="")

    archive_path = WEB_ROOT / "assets/press/clix-player-press-assets.zip"
    if archive_path.exists():
        with zipfile.ZipFile(archive_path, "r") as source:
            entries = [(info, source.read(info.filename)) for info in source.infolist()]
        archive_changed = False
        transformed: list[tuple[zipfile.ZipInfo, bytes]] = []
        for info, data in entries:
            if Path(info.filename).name.lower() == "readme.txt":
                try:
                    text = data.decode("utf-8")
                except UnicodeDecodeError as exc:
                    raise ValueError(f"Press archive README is not UTF-8: {info.filename}") from exc
                new_data = update_press_readme_text(text, site_url).encode("utf-8")
                archive_changed |= new_data != data
                data = new_data
            transformed.append((info, data))
        if archive_changed:
            changed.append("assets/press/clix-player-press-assets.zip")
            if not check:
                with tempfile.NamedTemporaryFile(
                    prefix="clix-press-", suffix=".zip", dir=archive_path.parent, delete=False
                ) as temporary:
                    temporary_path = Path(temporary.name)
                try:
                    with zipfile.ZipFile(temporary_path, "w") as destination:
                        for info, data in transformed:
                            destination.writestr(info, data)
                    temporary_path.replace(archive_path)
                finally:
                    temporary_path.unlink(missing_ok=True)
    return changed


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--check",
        action="store_true",
        help="fail if generated domain-dependent files are out of sync, without modifying them",
    )
    args = parser.parse_args()

    try:
        site_url = load_site_url()
        changed = []
        changed.extend(sync_html(site_url, args.check))
        for relative_path, expected in (
            ("sitemap.xml", expected_sitemap(site_url)),
            ("robots.txt", expected_robots(site_url)),
        ):
            if sync_text_file(WEB_ROOT / relative_path, expected, args.check):
                changed.append(relative_path)
        changed.extend(sync_press_page(site_url, args.check))
        changed.extend(sync_press_readme(site_url, args.check))
    except (OSError, ValueError, zipfile.BadZipFile) as exc:
        print(f"Domain sync failed: {exc}", file=sys.stderr)
        return 1

    if args.check:
        if changed:
            print("Domain-dependent files need synchronization:")
            for item in changed:
                print(f"  {item}")
            return 1
        print(f"Domain configuration is synchronized: {site_url}")
        return 0

    print(f"Synchronized website domain: {site_url}")
    if changed:
        print("Updated:")
        for item in changed:
            print(f"  {item}")
    else:
        print("All domain-dependent files were already up to date.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
