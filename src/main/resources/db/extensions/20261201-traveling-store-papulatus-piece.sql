--liquibase formatted sql

--changeset maple:20261201-traveling-store-papulatus-piece
-- Ordinary players access shop 1338 with the reusable traveling merchant card.
-- Match the existing GM shop price for Piece of Cracked Dimension (4031179).
INSERT INTO shopitems (shopid, itemid, price, pitch, position)
SELECT 1338, 4031179, 1, 0, 208
WHERE NOT EXISTS (SELECT 1 FROM shopitems WHERE shopid = 1338 AND itemid = 4031179);
