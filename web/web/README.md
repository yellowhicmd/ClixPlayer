# Clix Player — official website

A static, multi-page product site for **Clix Player**, an Android local music player. The home page is served from the web root; the other pages use clean directory routes:

- `/features/`
- `/screenshots/`
- `/about/`
- `/privacy-policy/` (the canonical privacy-policy URL)

The genuine Android screenshots live in `assets/screenshots/` and are used directly by the pages. They are not recreated or recoloured by the website theme.

## Run locally

Serve the `web` directory over HTTP so the same root-relative paths work as they do on the live site:

```bash
python3 -m http.server 4173
```

Open `http://localhost:4173/`.

## Deployment

Deploy the contents of this `web` directory to the Cloudflare Pages site root. Keep `_redirects` at that root so legacy `.html` links continue to reach the new clean routes.

## Domain configuration

The production website origin is defined once in `site-config.json`. If the domain changes, update only its `site_url` value. The GitHub Actions deployment workflow runs `scripts/sync-site-domain.py` before deploying, which synchronizes canonical URLs, Open Graph URLs, the sitemap, `robots.txt`, and the website address in the press-kit README (including the downloadable press archive).

To synchronize the generated files locally before previewing or deploying, run this from the repository root:

```bash
python3 scripts/sync-site-domain.py
```

To verify that all generated domain-dependent files are up to date without changing them, run:

```bash
python3 scripts/sync-site-domain.py --check
```
