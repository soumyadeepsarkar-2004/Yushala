-- Yushala Cloud Schema for Supabase Free Postgres
-- Paste into Supabase SQL Editor when upgrading from local JSON storage.

create table if not exists yushala_users (
  email text primary key,
  display_name text not null,
  password_salt text not null,
  password_hash text not null,
  created_at timestamptz not null default now()
);

create table if not exists yushala_sessions (
  id text primary key,
  user_email text not null references yushala_users(email) on delete cascade,
  name text not null,
  pitch text not null default 'C_SHARP_3',
  raga_id text not null default 'yaman',
  taal_id text not null default 'teentaal',
  bpm integer not null default 112,
  tempo_family text not null default 'MADHYA',
  a4_hz double precision not null default 440.0,
  fine_tune_cents integer not null default 0,
  updated_at timestamptz not null default now()
);

create table if not exists yushala_custom_ragas (
  id text primary key,
  user_email text not null references yushala_users(email) on delete cascade,
  name text not null,
  payload jsonb not null,
  updated_at timestamptz not null default now()
);

create table if not exists yushala_custom_loops (
  id text primary key,
  user_email text not null references yushala_users(email) on delete cascade,
  name text not null,
  instrument text not null,
  events jsonb not null,
  updated_at timestamptz not null default now()
);

create table if not exists yushala_backups (
  user_email text primary key references yushala_users(email) on delete cascade,
  snapshot jsonb not null,
  saved_at timestamptz not null default now()
);

create table if not exists yushala_community_items (
  id text primary key,
  author text not null,
  name text not null,
  item_type text not null default 'session',
  payload jsonb not null,
  published_at timestamptz not null default now()
);

create table if not exists yushala_sample_submissions (
  id text primary key,
  contributor_name text not null,
  contributor_link text not null default '',
  contact_email text not null default '',
  instrument text not null,
  pitch_label text not null default '',
  recording_url text not null,
  license text not null default 'CC-BY-4.0',
  notes text not null default '',
  status text not null default 'pending_review',
  submitted_at timestamptz not null default now()
);

-- Enable Row Level Security (server uses service_role key; clients never access tables directly)
alter table yushala_users enable row level security;
alter table yushala_sessions enable row level security;
alter table yushala_custom_ragas enable row level security;
alter table yushala_custom_loops enable row level security;
alter table yushala_backups enable row level security;
alter table yushala_community_items enable row level security;
alter table yushala_sample_submissions enable row level security;
