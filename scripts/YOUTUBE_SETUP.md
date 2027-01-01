# YouTube Data API v3 Setup (`YuShala Studio`)

1. Open [Google Cloud Console](https://console.cloud.google.com/) and create a project (e.g. `yushala-studio`).
2. Enable **YouTube Data API v3** under **APIs & Services → Library**.
3. Configure **OAuth consent screen** (External → add your email as a test user).
4. Under **APIs & Services → Credentials → Create Credentials → OAuth client ID**, choose **Desktop app** and download the JSON file.
5. Save that file **outside git** at:
   `C:\Users\shann\.yushala\youtube_client_secret.json`
6. Install Python libraries:
   ```powershell
   pip install google-api-python-client google-auth-oauthlib
   ```
7. Run your first upload (opens a one-time Google OAuth sign-in in your browser and caches the refresh token at `~\.yushala\youtube_token.json`):
   ```powershell
   python C:\projects\Yushala\scripts\youtube_upload.py `
     --file C:\projects\Yushala\docs\assets\yushala-promo.mp4 `
     --title "Stop paying for Sa. — Yushala (Free Open-Source Riyaz Studio)" `
     --description "Free, open-source Hindustani riyaz studio: https://yushala.vercel.app" `
     --thumbnail C:\projects\Yushala\web\public\assets\promo-poster.jpg `
     --privacy private
   ```
