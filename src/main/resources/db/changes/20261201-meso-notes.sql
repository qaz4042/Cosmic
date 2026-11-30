--liquibase formatted sql

--changeset maple:20261201-meso-notes
ALTER TABLE characters ADD COLUMN meso_notes_pending BIGINT NOT NULL DEFAULT 0;
--rollback ALTER TABLE characters DROP COLUMN meso_notes_pending;
