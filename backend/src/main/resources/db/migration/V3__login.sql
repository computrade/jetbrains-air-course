ALTER TABLE users ADD COLUMN password_hash varchar(100);

UPDATE users SET password_hash = '$2a$10$aQRVcFh7/oYrjCo3h8kWgeBvkEGTiqu8Aj7/PTSy/i1GQ6yg.Y6je' WHERE username = 'demo';
UPDATE users SET password_hash = '$2a$10$0iSMIcCRr1A4qHkVArsdvefGqy1YWc3AbYoPc.soCC9npx2LVB9sS' WHERE username = 'investor2';

ALTER TABLE users ALTER COLUMN password_hash SET NOT NULL;
