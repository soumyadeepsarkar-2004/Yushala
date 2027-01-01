#!/usr/bin/env python3
"""Official YouTube Data API v3 uploader for YuShala Studio.

Setup (one-time, see scripts/YOUTUBE_SETUP.md):
  pip install google-api-python-client google-auth-oauthlib

Usage:
  python scripts/youtube_upload.py \
    --file docs/assets/yushala-promo.mp4 \
    --title "Stop paying for Sa. — Yushala (Free Open-Source Riyaz Studio)" \
    --description "Free, open-source Hindustani riyaz studio: https://yushala.vercel.app" \
    --thumbnail web/public/assets/promo-poster.jpg \
    --privacy private
"""
import argparse
import os
import sys

SCOPES = ["https://www.googleapis.com/auth/youtube.upload"]


def get_service(client_secret_path: str, token_path: str):
    from google.auth.transport.requests import Request
    from google.oauth2.credentials import Credentials
    from google_auth_oauthlib.flow import InstalledAppFlow
    from googleapiclient.discovery import build

    creds = None
    if os.path.exists(token_path):
        creds = Credentials.from_authorized_user_file(token_path, SCOPES)
    if not creds or not creds.valid:
        if creds and creds.expired and creds.refresh_token:
            creds.refresh(Request())
        else:
            if not os.path.exists(client_secret_path):
                sys.exit(
                    f"Missing OAuth client file: {client_secret_path}\n"
                    "See scripts/YOUTUBE_SETUP.md for 2-minute setup instructions."
                )
            flow = InstalledAppFlow.from_client_secrets_file(client_secret_path, SCOPES)
            creds = flow.run_local_server(port=0)
        os.makedirs(os.path.dirname(os.path.abspath(token_path)), exist_ok=True)
        with open(token_path, "w", encoding="utf-8") as f:
            f.write(creds.to_json())
    return build("youtube", "v3", credentials=creds)


def main():
    parser = argparse.ArgumentParser(description="Upload a video to YuShala Studio via YouTube Data API v3.")
    parser.add_argument("--file", required=True, help="Path to MP4 video file")
    parser.add_argument("--title", required=True, help="Video title (max 100 chars)")
    parser.add_argument("--description", default="", help="Video description text")
    parser.add_argument("--thumbnail", default=None, help="Optional JPG/PNG thumbnail path")
    parser.add_argument("--tags", default="hindustaniclassical,riyaz,tanpura,tabla,harmonium,opensource", help="Comma-separated tags")
    parser.add_argument("--privacy", choices=["private", "unlisted", "public"], default="private", help="Visibility status")
    parser.add_argument("--publish-at", default=None, help="Optional ISO-8601 UTC schedule time (requires --privacy private)")
    parser.add_argument("--client-secret", default=os.path.join(os.path.expanduser("~"), ".yushala", "youtube_client_secret.json"))
    parser.add_argument("--token", default=os.path.join(os.path.expanduser("~"), ".yushala", "youtube_token.json"))
    args = parser.parse_args()

    if not os.path.exists(args.file):
        sys.exit(f"Video file not found: {args.file}")

    from googleapiclient.http import MediaFileUpload

    youtube = get_service(args.client_secret, args.token)

    status = {"privacyStatus": args.privacy, "selfDeclaredMadeForKids": False}
    if args.publish_at:
        status["privacyStatus"] = "private"
        status["publishAt"] = args.publish_at

    body = {
        "snippet": {
            "title": args.title[:100],
            "description": args.description,
            "tags": [t.strip() for t in args.tags.split(",") if t.strip()],
            "categoryId": "10",  # Music
        },
        "status": status,
    }

    media = MediaFileUpload(args.file, mimetype="video/mp4", resumable=True)
    request = youtube.videos().insert(part="snippet,status", body=body, media_body=media)

    print(f"Uploading {args.file} to YouTube ({args.privacy})...")
    response = None
    while response is None:
        prog, response = request.next_chunk()
        if prog:
            print(f"  {int(prog.progress() * 100)}%")

    video_id = response["id"]
    print(f"Uploaded! Video URL: https://www.youtube.com/watch?v={video_id}")

    if args.thumbnail and os.path.exists(args.thumbnail):
        youtube.thumbnails().set(videoId=video_id, media_body=MediaFileUpload(args.thumbnail)).execute()
        print(f"Thumbnail set from {args.thumbnail}")


if __name__ == "__main__":
    main()
