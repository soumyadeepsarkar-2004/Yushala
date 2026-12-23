# Yushala Cloud Backend

Zero-dependency Node.js REST API powering Yushala Pro cloud features:
- Account Register / Login (`scrypt` hashed passwords + signed bearer tokens)
- Session Sync (`GET/POST/DELETE /api/sessions`)
- Custom Ragas Sync (`GET/POST /api/ragas`)
- Custom Loops Sync (`GET/POST /api/loops`)
- Community Cloud Library (`GET/POST /api/community/items`)
- Full Backup & Restore (`POST /api/backup`, `GET /api/backup/latest`)

## Run Locally
```powershell
cd C:\projects\Yushala\backend
node server.js
```
Default URL: `http://localhost:8787` (Android emulator uses `http://10.0.2.2:8787`).

## Run API Smoke Test
Start the server in one terminal, then run:
```powershell
node test-api.js
```

## Deploy via Docker
```bash
docker build -t yushala-backend .
docker run -p 8787:8787 -v yushala_data:/app/data yushala-backend
```
