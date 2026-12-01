# Flyway migrations

Historical table and seed data remain under `db/tables` and `db/data`, managed by Liquibase.
Flyway baselines those existing schemas as version `1`.

Add new SQL migrations here using `V2__short_description.sql`, then `V3__...`, and so on.
Flyway applies them automatically at server startup after the legacy Liquibase baseline.
