# MahaGyani (महाज्ञानी) — by Lumopus

Production bilingual exam marathon preparation platform (`com.lumopus.mahagyani`) engineered for **BSEB (Bihar Board 10th & 12th)**, **CBSE (10th & 12th)**, **JEE Main**, **NEET UG**, and **SSC**.

## Monorepo Structure

```text
├── android/            # Native Android app (Kotlin + Jetpack Compose + Material 3 + Room + Firebase + FCM)
├── api/                # Vercel TypeScript Serverless API (YouTube transcripts, PDF parse, chunked AI extraction, BYOK, Doubt Solver)
├── supabase/           # Postgres migrations (extraction job queue, full-text question search, daily quota & analytics)
└── .github/workflows/  # CI pipeline (API Vitest + Android unit tests & APK/AAB builds)
```

## Key Production Features

- **Real Link-to-Questions Pipeline:** Fetches actual Hindi, English, or Hinglish YouTube captions (with honest `NO_CAPTIONS` fallback — never silently invents questions), supports binary PDF/TXT upload, and processes 4–12 hr marathons in resumable chunks with live progress & Smart Duplicate Merger.
- **Dual AI Mode:** Uses server `GEMINI_API_KEY` (Firebase ID token auth + Supabase daily quota) **or** user-supplied BYOK (`gemini` / `openai` / `anthropic`, bypasses server quota & never logged server-side).
- **Midnight Indigo + Electric Saffron Design System:** Full **Light / Dark / System** mode toggle with proper multi-weight **Plus Jakarta Sans** + **Noto Sans Devanagari** typography.
- **BSEB & CBSE Exam Patterns:** Official marking & timers (`BSEB 10th/12th +1/0`, `CBSE 10th/12th +1/0`, `JEE +4/-1`, `NEET +4/-1`, `SSC +2/-0.5`), strict post-submit locked OMR Arena, Mark for Review, Room auto-save & resume.
- **Study Superpowers:** Clickable YouTube timestamp deep-links, AI Doubt Solver inside Review, printable Hindi/English PDF Question Paper & Answer Key export, SM-2 Spaced Repetition Flashcards, offline test caching, and FCM Push Alerts.

## Quick Setup

1. **API Tests (local):**
   ```powershell
   cd api
   npm ci
   npm test
   npm run build
   ```
2. **Firebase Prod Project:** Create a new project (e.g. `lumopus-mahagyani`), register Android package `com.lumopus.mahagyani`, place `google-services.json` into `android/app/`, deploy `android/firestore.rules`, and grant admin claim via:
   ```powershell
   cd api
   $env:ADMIN_EMAIL="you@example.com"
   npx tsx scripts/set-admin-claim.ts
   ```
3. **Supabase:** Run `supabase/migrations/0001_initial_schema.sql` in your Supabase project SQL Editor or CLI.
4. **Vercel:** Deploy `api/` with the env vars listed in `.env.example`, then set `API_BASE_URL` for the Android app.
