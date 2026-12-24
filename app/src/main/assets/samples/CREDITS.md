# Acoustic Sample Credits

Yushala bundles real, open-source acoustic recordings under permissive licenses:

- **Tabla bols (`dha`, `dhin`, `dhi`, `dhun`, `ge`, `ga`, `ke`, `na`, `ta`, `ti`, `tin`, `tun`), Tanpura drone (`tanpura_g.wav`), and Ghungru/Manjeera (`manjeera_*.wav`)**
  - Source: [oormicreations/naad](https://github.com/oormicreations/naad)
  - License: The MIT License (MIT), Copyright (c) Oormi Creations and Contributors.
  - Processing: Trimmed leading silence, converted to 44.1 kHz 16-bit mono PCM WAV, and peak-normalized for real-time pitch-shifted playback inside Yushala's hybrid audio engine.

- **Indian Harmonium multi-sampled reed anchors (`harm_g2.wav`, `harm_c3.wav`, `harm_f3.wav`, `harm_b3.wav`, `harm_d4.wav`, `harm_f4.wav`)**
  - Original recordings: [rtalwar26/midi-harmonium](https://github.com/rtalwar26/midi-harmonium) (ISC License)
  - SoundFont packaging: [ledlaux/harmonium-companion](https://github.com/ledlaux/harmonium-companion) (MIT License, Vadims Maksimovs / Bytes & Bellows)
  - Processing: Extracted 6 evenly spaced anchor notes (22.05 kHz 16-bit mono PCM WAV, 2.40 s each, DC-removed, peak-normalized to -1.4 dBFS) so pitch shifting across octaves stays within +/-2.5 semitones.

- **Downloadable Pack: Swar Sangam Tanpura & Swarmandal (`tanpura-swarmandal-cc0-v1.zip`)**
  - Source: [luckylittleraven on Freesound](https://freesound.org/people/luckylittleraven/) (IDs `416605`, `416598`, `416606`, `415464`, `415467`)
  - License: Creative Commons 0 (CC0 1.0 Public Domain Dedication)
  - Processing: Mono 44.1 kHz, DC high-pass, silence-trimmed, loudness-normalized (`loudnorm`), and compressed to Ogg Vorbis (`-q:a 5`, `5.57 MB` raw WAV -> `261 KB` `.zip`).
