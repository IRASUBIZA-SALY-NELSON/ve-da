-- Reports the user chose to send from a confirmed-dangerous warning. The ONLY message text Veda keeps.
-- The same scam reported by many people is one row with a growing report_count.
CREATE TABLE scam_reports (
  id                bigserial PRIMARY KEY,
  content_hash      text        NOT NULL UNIQUE,
  kind              text        NOT NULL CHECK (kind IN ('MESSAGE', 'NUMBER', 'LINK', 'USSD')),
  content           text        NOT NULL CHECK (char_length(content) BETWEEN 1 AND 2000),
  locale            text        CHECK (locale IS NULL OR char_length(locale) <= 8),
  note              text        CHECK (note IS NULL OR char_length(note) <= 500),
  report_count      integer     NOT NULL DEFAULT 1,
  status            text        NOT NULL DEFAULT 'new' CHECK (status IN ('new', 'confirmed', 'rejected')),
  first_reported_at timestamptz NOT NULL DEFAULT now(),
  last_reported_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX scam_reports_review ON scam_reports (status, report_count DESC);
CREATE INDEX scam_reports_age    ON scam_reports (last_reported_at);

-- Scam phone numbers a human has vetted. The engine marks these as dangerous.
CREATE TABLE registry_numbers (
  number   text        PRIMARY KEY CHECK (number ~ '^07[2389][0-9]{7}$'),
  source   text,
  added_at timestamptz NOT NULL DEFAULT now()
);
