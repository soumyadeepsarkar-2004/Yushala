import { RELEASES_URL } from "@/lib/catalog";

const STEPS = [
  {
    num: "01",
    title: "Install and play offline",
    body: "Download the Android APK from GitHub Releases and launch it. Every instrument, raga, taal, pitch tuner, and WAV recorder runs offline with no account required.",
  },
  {
    num: "02",
    title: "Set pitch, raga, and taal",
    body: "Pick your Sa pitch and 432 or 440 Hz reference, select from 112 ragas or edit individual shruti cent offsets, and choose from 61 taals across seven tempo families.",
  },
  {
    num: "03",
    title: "Record practice sessions locally",
    body: "Tap REC in the header to capture 44.1 kHz stereo WAV files blending your microphone with accompaniment. Recordings remain privately on your phone.",
  },
  {
    num: "04",
    title: "Back up optionally to the cloud",
    body: "Open the Cloud tab to sign in or register. Back up sessions, custom ragas, and custom loops to Supabase Postgres, or pull shared community presets.",
  },
];

const FAQS = [
  {
    q: "Do I need an account to practice with Yushala?",
    a: "No. Offline playback, synthesis, tuner, MIDI, and local WAV recording work without signing in. Accounts are only needed for cloud backup and community loop sharing.",
  },
  {
    q: "Where are WAV recordings saved?",
    a: "Recordings stay locally on your Android device for privacy and instant playback or sharing, matching how commercial riyaz apps isolate audio files. Cloud backup stores lightweight JSON metadata only.",
  },
  {
    q: "Does Yushala support Hindi and French?",
    a: "Yes. Interface strings support English, Hindi, and French inside Settings alongside Indian sargam and Western note notation.",
  },
  {
    q: "How is Yushala free without ads?",
    a: "Audio synthesis runs natively on the phone. The optional cloud backend runs on free-tier Render paired with Supabase Postgres and a scheduled GitHub Actions keep-alive check.",
  },
];

export default function GuidePage() {
  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="border-b border-rule pb-8">
        <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
          User guide and FAQ
        </h1>
        <p className="mt-3 max-w-2xl text-base text-muted">
          Setup steps for offline riyaz, WAV recording, and cloud backup.
        </p>
      </header>

      <section className="mt-6 divide-y divide-rule">
        {STEPS.map((s) => (
          <div
            key={s.num}
            className="grid gap-4 py-8 md:grid-cols-[80px_minmax(0,0.7fr)_minmax(0,1.3fr)] md:items-baseline md:gap-8"
          >
            <span className="figure text-3xl text-muted">{s.num}</span>
            <h2 className="font-display text-2xl font-medium text-ink">
              {s.title}
            </h2>
            <p className="max-w-2xl text-sm leading-relaxed text-ink-2">
              {s.body}
            </p>
          </div>
        ))}
      </section>

      <section className="mt-16 max-w-3xl">
        <h2 className="font-display text-4xl font-medium tracking-tight text-ink">
          Frequently asked questions
        </h2>
        <div className="mt-6 divide-y divide-rule border-t border-rule">
          {FAQS.map((item) => (
            <div key={item.q} className="py-6">
              <h3 className="font-sans text-base font-medium text-ink">
                {item.q}
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-muted">
                {item.a}
              </p>
            </div>
          ))}
        </div>
      </section>

      <div className="mt-12">
        <a href={RELEASES_URL} className="btn-ember">
          Download Android APK
        </a>
      </div>
    </div>
  );
}
