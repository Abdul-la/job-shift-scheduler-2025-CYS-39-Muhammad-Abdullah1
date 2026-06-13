# Shift Scheduler

A simple **employee shift roster** app: MySQL database, Java backend (JDK `HttpServer`), and HTML/CSS/JavaScript frontend.

Plan weekly shifts, assign staff, detect conflicts, and publish the schedule.

## Features

- **Employees** — name, role, max hours per week
- **Shift templates** — reusable slot types (Morning, Afternoon, etc.)
- **Weekly schedule** — 7-day grid, manual assign, fill week from templates
- **Conflicts** — overlapping shifts, understaffed slots, overtime vs max hours
- **Publish** — lock a week after fixing blocking conflicts (overlap, overtime)

## Prerequisites

- Java 17+
- Maven 3.9+
- MySQL 8+

## Setup

1. **Create the database**

   ```bash
   mysql -u root -p < sql/001_schema.sql
   mysql -u root -p < sql/002_seed.sql
   ```

2. **Configure MySQL**

   Set your MySQL password in **one** of these places:

   - `src/main/resources/application.properties` (then run `mvn package`), **or**
   - `application.properties` in the project root (same folder where you run `java -jar`), **or**
   - Environment variable: `DB_PASSWORD=your_password`

   Copy from `application.properties.example` if needed. The app will fail fast if `db.password` is empty.

3. **Build and run** (from project root)

   ```bash
   mvn -q package
   java -jar target/job-scheduler-1.0.0.jar
   ```

4. Open **http://localhost:8080** in your browser (do not open `index.html` directly from disk — CSS/JS use the server).

   To verify CSS loads: **http://localhost:8080/css/styles.css** should show the stylesheet, not HTML.

## API (prefix `/api`)

| Method | Path | Description |
|--------|------|-------------|
| GET | `/dashboard` | Summary stats |
| GET | `/schedule/week?start=YYYY-MM-DD` | Week roster (auto-creates draft period) |
| POST | `/schedule/generate` | Body: `{ "periodId": 1 }` — add templates × 7 days |
| POST | `/schedule/publish` | Body: `{ "periodId": 1 }` |
| GET/POST | `/employees` | List / create |
| PUT/DELETE | `/employees/{id}` | Update / delete |
| GET/POST | `/templates` | Shift templates |
| POST | `/shifts` | Add custom shift |
| POST | `/shifts/from-template` | Add from template |
| DELETE | `/shifts/{id}` | Remove shift |
| POST | `/assignments` | Body: `{ "shiftId", "employeeId" }` |
| DELETE | `/assignments/{id}` | Unassign |

## Project layout

```
sql/                 MySQL schema + seed data
src/main/java/       Java API + services
frontend/            Static HTML/CSS/JS
```

## Note on older versions

If you previously ran the **background job runner** (cron/HTTP tasks), re-run `sql/001_schema.sql` — it drops the old `jobs` / `job_runs` tables and creates shift tables.
