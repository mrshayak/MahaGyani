# MahaGyani (महाज्ञानी)

Clean, production-ready bilingual exam marathon platform (`com.lumopus.mahagyani`) for **BSEB (Bihar Board 10th & 12th)**, **CBSE**, **JEE Main**, **NEET UG**, and **SSC**.

## Clean Monorepo Structure

```text
├── admin/              # React + TypeScript + Tailwind v4 Admin Console (Supabase + APK Mail Sender)
├── admin-android/      # Lightweight Android APK wrapper for Admin Console (com.lumopus.mahagyani.admin)
├── android/            # Native Android Student App (Kotlin + Compose + Room + Firebase + FCM)
├── api/                # Vercel TypeScript API (YouTube transcripts, PDF parse, chunked AI, Doubt Solver, Resend APK mail)
├── scripts/            # build-apks.sh — 1-command Codespaces/Linux builder for BOTH APKs
├── supabase/           # Single ordered migration folder (0001_initial_schema.sql, 0002_admin_console.sql)
└── .github/workflows/  # CI pipeline (API, Admin Web, Admin APK, Student APK)
```

## Build Both APKs in 1 Command (GitHub Codespaces)

```bash
chmod +x scripts/build-apks.sh
./scripts/build-apks.sh
```

Output APKs appear in `dist-apks/`:
- `dist-apks/MahaGyani-Student.apk`
- `dist-apks/MahaGyani-Admin.apk`

Right-click either file in Codespaces Explorer → **Download** and install on Android.

## Quick Local Commands

- **Admin Console:** `cd admin && npm install && npm run dev` (runs at http://localhost:5174/admin/login)
- **API Tests:** `cd api && npm install && npm test && npm run build`
- **Admin Tests:** `cd admin && npm test && npm run build`
- **Database Setup:** Run [0001_initial_schema.sql](supabase/migrations/0001_initial_schema.sql) and [0002_admin_console.sql](supabase/migrations/0002_admin_console.sql) in Supabase SQL Editor (`Ctrl + A` → Run).
