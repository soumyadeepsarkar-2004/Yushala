# Yushala Documentation

Complete technical documentation for **Yushala** — an open-source Hindustani classical music accompaniment studio across Android, Next.js web, and a Render + Supabase Postgres cloud backend.

## Live Surfaces
- **Product Web Studio (Next.js 15 on Vercel):** [yushala.vercel.app](https://yushala.vercel.app)
- **Interactive Documentation Portal (GitHub Pages):** [soumyadeepsarkar-2004.github.io/Yushala](https://soumyadeepsarkar-2004.github.io/Yushala/)
- **Latest Android APK:** [GitHub Releases](https://github.com/soumyadeepsarkar-2004/Yushala/releases/latest)
- **Live Cloud API Health:** [yushala-cloud-backend.onrender.com/api/health](https://yushala-cloud-backend.onrender.com/api/health)
- **Source Code:** [soumyadeepsarkar-2004/Yushala](https://github.com/soumyadeepsarkar-2004/Yushala)

## Documentation Pages
- [Overview, Architecture & Offline-First Model](https://soumyadeepsarkar-2004.github.io/Yushala/index.html)
- [Audio Engine, Just Intonation DSP, Catalogs & Localization](https://soumyadeepsarkar-2004.github.io/Yushala/instruments.html)
- [Backend REST API, Dual Auth, Supabase Schema, Env Vars & Troubleshooting](https://soumyadeepsarkar-2004.github.io/Yushala/guide.html)
- [Contributing, Promo Media Workflow & Coding Standards](https://soumyadeepsarkar-2004.github.io/Yushala/contributing.html)
- [CONTRIBUTING.md](https://github.com/soumyadeepsarkar-2004/Yushala/blob/main/CONTRIBUTING.md)

## Free Cloud Architecture
- **API Hosting:** Render Free Web Service (Docker, Singapore)
- **Database & Auth:** Supabase Free Postgres (`backend/supabase-schema.sql`, 6 RLS-enabled tables) + Supabase Auth (`anon` key wired into Android, dual JWT + HMAC verification in `backend/server.js`)
- **Uptime Ping:** GitHub Actions `.github/workflows/keep-alive.yml`
