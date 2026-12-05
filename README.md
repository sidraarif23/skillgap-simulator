# SkillGap Simulator

**Evidence-Based Job-Readiness Assessment Platform** (CSE Mini Project)

SkillGap Simulator evaluates practical readiness for entry-level technical roles (`Java Developer Intern` in this MVP) using short practical tasks across four skills (**Java Fundamentals**, **Object-Oriented Programming**, **SQL & Relational Queries**, and **Basic Data Structures**). It separates skills into **Demonstrated** (`>= 75%`), **Needs Improvement** (`< 75%`), and **Untested** (`0` tasks attempted), then recommends targeted practice drills and tracks multi-attempt progress.

## Tech Stack
- **Frontend**: React 19 + React Router + Vite (`frontend/`)
- **Backend**: Java 21 + Spring Boot 3.4 (`backend/`) with Maven Wrapper (`mvnw.cmd`)
- **Database**: Supabase (PostgreSQL, default `supabase` profile) + H2 in-memory (`dev` profile for tests/offline) + MySQL 8 (`mysql` profile)
- **Evaluation**: Deterministic rule-based rubric checks + isolated read-only SQL sandbox (no arbitrary Java code execution)

## Project Structure
```text
skillgap-simulator/
├── backend/                  # Spring Boot 3 backend + Maven Wrapper
│   ├── mvnw.cmd              # Maven Wrapper for Windows
│   └── src/main/
│       ├── java/com/skillgap/
│       │   ├── config/       # CORS, BCrypt, Question Bank & Demo User Seeder
│       │   ├── controller/   # REST API controllers (/api/auth, /api/roles, /api/attempts, /api/practice, /api/progress)
│       │   ├── dto/          # Request/Response records
│       │   ├── evaluation/   # ConceptCheck, Debugging, CodingTask, and SqlSandbox evaluators
│       │   ├── exception/    # Global API exception handling
│       │   ├── model/        # JPA entities & status enums
│       │   ├── repository/   # Spring Data JPA repositories
│       │   ├── security/     # HMAC-SHA256 TokenService & AuthFilter
│       │   └── service/      # Role, Assessment, Report & Progress business logic
│       └── resources/
│           ├── application.yml
│           ├── application-supabase.yml
│           ├── application-dev.yml
│           ├── application-mysql.yml
│           ├── schema-postgres.sql
│           ├── data-postgres.sql
│           ├── schema.sql
│           ├── data.sql
│           └── seed/questions.json
├── frontend/                 # React + Vite web application
│   └── src/
│       ├── api/              # Fetch wrapper & session helpers
│       ├── components/       # Navbar & status badges
│       ├── context/          # AuthContext
│       ├── pages/            # Login, Roles/Skill Map, Assessment, Report, Progress History
│       └── styles/           # Clean emerald academic theme
└── database/
    ├── schema-postgres.sql   # Standalone PostgreSQL / Supabase schema reference
    └── schema.sql            # Standalone MySQL 8 / H2 schema reference
```

## Quick Start (Supabase PostgreSQL Mode — Default)

### 1. Configure Supabase Credentials
1. In your Supabase Dashboard, go to **Connect** → **Session pooler** (port `5432`, IPv4-compatible) or **Transaction pooler** (port `6543`).
2. Copy `.env.example` to `.env` in `skillgap-simulator/` (or `backend/.env`) and fill in your credentials:
   ```properties
   SUPABASE_DB_HOST=aws-0-YOUR-REGION.pooler.supabase.com
   SUPABASE_DB_PORT=5432
   SUPABASE_DB_NAME=postgres
   SUPABASE_DB_USER=postgres.YOUR_PROJECT_REF
   SUPABASE_DB_PASSWORD=YOUR_SUPABASE_DB_PASSWORD
   ```

### 2. Start the Backend (Port `8080`)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
- Runs with the `supabase` profile by default (connects to Supabase PostgreSQL over SSL).
- Automatically creates tables (`schema-postgres.sql`), seeds the role/skills (`data-postgres.sql`), loads 20 questions (`seed/questions.json`), and creates demo accounts.

### 3. Start the Frontend (Port `5173`)
```powershell
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` in your browser and click **One-Click Demo Student Login** (`student@skillgap.edu` / `student123`), or register a new student account.

## Offline / Local Profiles (`dev` H2 or `mysql`)
- **In-memory H2 (`dev`)**: `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev`
- **Local MySQL 8 (`mysql`)**: `.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=mysql` (uses `MYSQL_USER` / `MYSQL_PASSWORD`)

## Running Backend Tests
```powershell
cd backend
.\mvnw.cmd test
```
