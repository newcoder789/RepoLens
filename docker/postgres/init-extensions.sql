CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
```[cite: 4]

### What Each Extension Does
* **`vector` (`pgvector`):** Adds the `vector` data type and similarity search operators/indexes so you can store code chunk embeddings and run vector searches inside PostgreSQL.
* **`hstore`:** Stores key-value pairs in a single PostgreSQL column, handy for flexible metadata attributes.
* **`"uuid-ossp"`:** Provides functions for generating UUIDs (such as `uuid_generate_v4()`) in SQL.[cite: 4]

### Quick Setup Note
* Place this file at `docker/postgres/init-extensions.sql` relative to your `docker-compose.yml` so the volume mount picks it up on first database initialization.
* Because PostgreSQL only runs `/docker-entrypoint-initdb.d/` scripts when initializing a brand-new data directory, if you already created the volume before adding the script, run `docker compose down -v` and then `docker compose up -d` so the extensions are created cleanly[cite: 3, 4].