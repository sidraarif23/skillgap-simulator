-- Optional certificate URL or uploaded certificate attachment for user accomplishments

ALTER TABLE user_accomplishments ADD COLUMN IF NOT EXISTS certificate_url TEXT;
