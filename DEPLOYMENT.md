# Deployment

- **API**: `cd backend && mvn -DskipTests package` → `java -jar target/expenseflow-backend-2.0.0.jar`. Works on any JVM host (Render, Railway, Fly.io, a VPS) or in Docker.
- **Database**: set `DATABASE_URL=jdbc:postgresql://host/db`, `DATABASE_USER`, `DATABASE_PASSWORD` (Neon/Supabase work). Default is a local H2 file — fine for demos only.
- **Receipts**: stored in `UPLOAD_DIR` (default `./uploads`) — mount a persistent volume, or the files vanish on restart.
- **Must set**: `JWT_SECRET` (32+ random chars), `CORS_ORIGINS` (your UI origin), `SEED_DEMO=false`, SMTP vars for password emails.
- **UI**: `cd client && VITE_API_URL=https://your-api/api npm run build`, then host `client/dist` (Vercel, Netlify, any static host; add an SPA fallback to `index.html`).
