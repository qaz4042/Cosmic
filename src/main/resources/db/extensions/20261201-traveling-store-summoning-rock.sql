--liquibase formatted sql

--changeset maple:20261201-traveling-store-summoning-rock
-- Summoning Rock for Shadow Partner and other skills, priced like the GM shop.
INSERT INTO shopitems (shopid, itemid, price, pitch, position)
SELECT 1338, 4006001, 1, 0, 212
WHERE NOT EXISTS (SELECT 1 FROM shopitems WHERE shopid = 1338 AND itemid = 4006001);
