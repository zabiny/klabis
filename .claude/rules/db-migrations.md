---
paths:
  - "backend/src/main/resources/db/migration/**"
---

# Database migrations

Do not add new migration scripts — update the best fitting existing one: domain DDL into `V001`, OAuth2 tables `V002`, Modulith tables `V003`. The application is not in production yet and H2 resets on every restart.
