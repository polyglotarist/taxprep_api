-- Staff details: a name people recognise and, for preparers, how many open returns they can carry.
ALTER TABLE app_user ADD COLUMN full_name VARCHAR(100);
ALTER TABLE app_user ADD COLUMN capacity INT CHECK (capacity IS NULL OR capacity BETWEEN 1 AND 500);
