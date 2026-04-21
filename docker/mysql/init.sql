-- Runs once on first container start (only if the volume is empty).
-- Hibernate's ddl-auto=update creates the tables — this script only
-- sets up the charset and grants to be safe across MySQL versions.

ALTER DATABASE queuedb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Grant all privileges to the app user on the queue database
GRANT ALL PRIVILEGES ON queuedb.* TO 'queueuser'@'%';
FLUSH PRIVILEGES;