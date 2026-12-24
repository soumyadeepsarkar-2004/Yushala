"use client";

import { FormEvent, useState } from "react";
import { MicNoiseCheck } from "@/components/MicNoiseCheck";
import { API_BASE, REPO_URL } from "@/lib/catalog";

const RECORDING_SPECS = [
  {
    instrument: "Tanpura",
    takes: "12 open plucks (4 strings at C#3, F#3, A3)",
    notes: "Pluck once gently every 8 seconds and let the jawari tail decay fully to silence.",
  },
  {
    instrument: "Tabla",
    takes: "30 single hits (10 core bols x 3 strengths)",
    notes: "Soft, medium, and loud for Dha, Dhin, Dhi, Ge, Na, Ta, Tin, Ti, Ke, and Tun.",
  },
  {
    instrument: "Harmonium",
    takes: "6 sustained notes (G2, C3, F3, B3, D4, F4)",
    notes: "Hold each note cleanly for 4 seconds with steady bellows pressure.",
  },
  {
    instrument: "Swarmandal",
    takes: "6 to 8 single steel-wire plucks",
    notes: "Spaced across two octaves with full natural ring out.",
  },
];

export default function ContributePage() {
  const [contributorName, setContributorName] = useState("");
  const [contributorLink, setContributorLink] = useState("");
  const [contactEmail, setContactEmail] = useState("");
  const [instrument, setInstrument] = useState("tanpura");
  const [pitchLabel, setPitchLabel] = useState("");
  const [recordingUrl, setRecordingUrl] = useState("");
  const [license, setLicense] = useState("CC-BY-4.0");
  const [notes, setNotes] = useState("");
  const [consent, setConsent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [result, setResult] = useState<{ ok: boolean; text: string } | null>(null);

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!consent) {
      setResult({ ok: false, text: "Confirm that you own the recording and grant the selected open license." });
      return;
    }
    setSubmitting(true);
    setResult(null);
    try {
      const res = await fetch(`${API_BASE}/api/sample-submissions`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contributorName,
          contributorLink,
          contactEmail,
          instrument,
          pitchLabel,
          recordingUrl,
          license,
          notes,
        }),
      });
      const json = (await res.json()) as { ok?: boolean; id?: string; error?: string };
      if (!res.ok) throw new Error(json.error || `HTTP ${res.status}`);
      setResult({
        ok: true,
        text: `Submission logged (${json.id}). Once reviewed and normalized via our FFmpeg QA pipeline, it will be credited directly inside Yushala.`,
      });
      setRecordingUrl("");
      setPitchLabel("");
      setNotes("");
    } catch (err) {
      setResult({
        ok: false,
        text: err instanceof Error ? err.message : "Could not submit right now.",
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-[1380px] px-6 py-12 md:px-10 md:py-16">
      <header className="border-b border-rule pb-8">
        <h1 className="font-display text-5xl font-medium tracking-tight text-ink sm:text-6xl">
          Contribute acoustic recordings
        </h1>
        <p className="mt-4 max-w-2xl text-base leading-relaxed text-muted">
          Record clean instrument notes and earn permanent credit inside Yushala.
        </p>
      </header>

      <section className="mt-10 grid gap-10 lg:grid-cols-[1.05fr_0.95fr]">
        <div className="space-y-8">
          <MicNoiseCheck />

          <div>
            <h2 className="font-display text-3xl font-medium text-ink">
              What to record
            </h2>
            <p className="mt-2 text-sm text-muted">
              Record mono WAV or FLAC (44.1 or 48 kHz) inside a quiet carpeted
              room with ceiling fans switched off. Even a modern phone mic 30 cm
              from the instrument works when the room is silent.
            </p>
            <div className="mt-5 divide-y divide-rule border-y border-rule">
              {RECORDING_SPECS.map((spec) => (
                <div key={spec.instrument} className="py-4">
                  <div className="flex flex-wrap items-baseline justify-between gap-2">
                    <h3 className="font-sans text-base font-medium text-ink">
                      {spec.instrument}
                    </h3>
                    <span className="mono text-xs text-ink-2">{spec.takes}</span>
                  </div>
                  <p className="mt-1 text-sm text-muted">{spec.notes}</p>
                </div>
              ))}
            </div>
          </div>

          <div className="border-t border-rule pt-6 text-sm text-muted">
            <h2 className="font-display text-2xl font-medium text-ink">
              What you receive
            </h2>
            <ul className="mt-3 space-y-2 text-ink-2">
              <li>
                Permanent credit on the selectable instrument card in the
                Android app, web studio, and CREDITS.md.
              </li>
              <li>
                Direct link to your YouTube channel, Instagram profile, school,
                or website.
              </li>
              <li>
                Free lifetime access: every contributor pack stays open-source
                under CC0 or CC-BY 4.0 with no paywalls.
              </li>
            </ul>
            <p className="mt-4 text-xs text-muted">
              Maintainers package approved submissions using{" "}
              <a
                href={`${REPO_URL}/blob/main/scripts/build_sample_pack.py`}
                className="text-ink underline underline-offset-4 hover:text-ink-2"
              >
                scripts/build_sample_pack.py
              </a>
              .
            </p>
          </div>
        </div>

        <form onSubmit={onSubmit} className="well h-fit space-y-5 p-6 sm:p-8">
          <h2 className="font-display text-3xl font-medium text-ink">
            Submit a recording link
          </h2>
          <p className="text-sm text-muted">
            Upload your raw folder to Google Drive, Dropbox, GitHub, or
            Archive.org and paste the shareable link below for review.
          </p>

          <label className="block">
            <span className="mb-1.5 block text-sm font-medium text-ink">
              Credit name
            </span>
            <input
              type="text"
              required
              value={contributorName}
              onChange={(e) => setContributorName(e.target.value)}
              placeholder="Your name, gharana, or studio"
              className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
            />
          </label>

          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block">
              <span className="mb-1.5 block text-sm font-medium text-ink">
                Instrument
              </span>
              <select
                value={instrument}
                onChange={(e) => setInstrument(e.target.value)}
                className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink focus:border-ink focus:outline-none"
              >
                <option value="tanpura">Tanpura</option>
                <option value="tabla">Tabla</option>
                <option value="harmonium">Harmonium</option>
                <option value="swarmandal">Swarmandal</option>
                <option value="manjeera">Manjeera</option>
                <option value="other">Other</option>
              </select>
            </label>

            <label className="block">
              <span className="mb-1.5 block text-sm font-medium text-ink">
                Pitch / tuning
              </span>
              <input
                type="text"
                value={pitchLabel}
                onChange={(e) => setPitchLabel(e.target.value)}
                placeholder="e.g. C#3 Pa-Sa-Sa-Sa"
                className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
              />
            </label>
          </div>

          <label className="block">
            <span className="mb-1.5 block text-sm font-medium text-ink">
              Recording folder URL
            </span>
            <input
              type="url"
              required
              value={recordingUrl}
              onChange={(e) => setRecordingUrl(e.target.value)}
              placeholder="https://drive.google.com/..."
              className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
            />
          </label>

          <div className="grid gap-4 sm:grid-cols-2">
            <label className="block">
              <span className="mb-1.5 block text-sm font-medium text-ink">
                Profile or channel link
              </span>
              <input
                type="url"
                value={contributorLink}
                onChange={(e) => setContributorLink(e.target.value)}
                placeholder="https://youtube.com/@..."
                className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
              />
            </label>

            <label className="block">
              <span className="mb-1.5 block text-sm font-medium text-ink">
                License
              </span>
              <select
                value={license}
                onChange={(e) => setLicense(e.target.value)}
                className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink focus:border-ink focus:outline-none"
              >
                <option value="CC-BY-4.0">CC-BY 4.0 (credit required)</option>
                <option value="CC0">CC0 (public domain)</option>
                <option value="MIT">MIT</option>
              </select>
            </label>
          </div>

          <label className="block">
            <span className="mb-1.5 block text-sm font-medium text-ink">
              Contact email (optional)
            </span>
            <input
              type="email"
              value={contactEmail}
              onChange={(e) => setContactEmail(e.target.value)}
              placeholder="Used only if we have a question"
              className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
            />
          </label>

          <label className="block">
            <span className="mb-1.5 block text-sm font-medium text-ink">
              Mic and room notes
            </span>
            <textarea
              rows={3}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Instrument maker, mic used, tuning reference (440/432 Hz)"
              className="w-full rounded-sm border border-rule-strong bg-paper px-3.5 py-2.5 text-sm text-ink placeholder:text-muted focus:border-ink focus:outline-none"
            />
          </label>

          <label className="flex items-start gap-3 text-sm text-ink-2">
            <input
              type="checkbox"
              checked={consent}
              onChange={(e) => setConsent(e.target.checked)}
              className="mt-1 h-4 w-4 accent-ember"
            />
            <span>
              I recorded this audio myself (or hold rights to share it) and
              grant Yushala permission to trim, tune, compress, and distribute
              it under {license}.
            </span>
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="btn-ember w-full"
          >
            {submitting ? "Submitting" : "Submit recording for review"}
          </button>

          {result && (
            <p
              className={`text-sm ${result.ok ? "text-ink" : "text-ember"}`}
              role="status"
            >
              {result.text}
            </p>
          )}
        </form>
      </section>
    </div>
  );
}
