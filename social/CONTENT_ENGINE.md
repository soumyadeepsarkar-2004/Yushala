# Yushala Multi-Platform Content Engine

Every platform gets **native format, native hook, and native goal** — never copy-pasted text.

## Audit of Published Posts (Real Data, Jan 2027)

| Platform | Post | Observed Result | Key Takeaway |
| --- | --- | --- | --- |
| **Instagram** (`@yushalastudio`) | `DhVLUamqqMz/` (Reel) | `127` views, `2` likes | Stronger initial hook & distribution |
| **Instagram** (`@yushalastudio`) | `DhV2nKeK0Lj/` (v3 Reel) | `47` views, `2` likes | Test tighter first-second audio hook + on-screen problem text |
| **Instagram** (`@yushalastudio`) | `DhqGKh_qvpt/` (Feed post) | Live | Educational/feature carousels drive saves |
| **Reddit** (`r/icm`) | `1ysrwdp` | `12` upvotes, `4` real user comments | Top 3 objections: (1) web synth vs Android real samples, (2) audio realism, (3) Alankars beyond scales |
| **X** (`@yushalastudio`) | `5` live posts | Low impressions on text-only tweets | Attach short audio/video clips & comparisons to earn replies |
| **YouTube** (`YuShala Studio`) | `EI_1-YvDZdo` (Short, public) + `GPpViG9la8E` (private) | Automated API live | Upload 15–25s vertical Shorts with pure audio comparisons |

---

## Platform-Specific Rules

### 1. Instagram (`@yushalastudio`) — Goal: Reach & Saves
- **Formats:** `9:16` Reels (`12–22s`), `1080×1350` educational Carousels (`5–7` slides).
- **Best Topics:** Raga comparison audio hooks, "Free vs. ₹499/mo", visual Teentaal cycle breakdowns, Alankar vocal warmups.
- **Rule:** First 1.5s MUST have motion + clear audio + bold 4-word headline.

### 2. YouTube (`YuShala Studio`) — Goal: Search Discovery & Subscribers
- **Formats:** Shorts (`9:16`, automated via `scripts/youtube_upload.py`) + 1–3 min Landscape demos (`16:9`).
- **Best Topics:** `"Raga Yaman Tanpura C#"`, `"Teentaal practice 112 BPM"`, `"Free open-source iTablaPro alternative"`.
- **Rule:** Searchable keyword in title + clean link to `yushala.vercel.app` in description.

### 3. X (`@yushalastudio`) — Goal: Builders, Musicians & GitHub Stars
- **Formats:** Short demo video tweets, build-in-public changelogs (e.g., Reddit feedback → shipped in 24h), polls.
- **Rule:** Keep under 280 chars; include real clips or screenshots whenever possible.

### 4. Reddit (`r/icm`, `r/SideProject`) — Goal: Honest Feedback & Early Users
- **Formats:** Transparent builder updates, audio quality comparisons, open-source feature asks.
- **Rule:** Follow each subreddit's flair/self-promo rules strictly; answer every comment humbly.
