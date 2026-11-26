--liquibase formatted sql

--changeset maple:20261126-traveling-store-pet-food
INSERT INTO shopitems (shopid, itemid, price, pitch, position)
SELECT 1338, 2120000, 30, 0, 204
WHERE NOT EXISTS (SELECT 1 FROM shopitems WHERE shopid = 1338 AND itemid = 2120000);
