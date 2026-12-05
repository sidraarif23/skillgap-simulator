# SkillGap Simulator

**Evidence-Based Job-Readiness Assessment Platform** (CSE Mini Project)

SkillGap Simulator evaluates practical readiness for entry-level technical roles (`Java Developer Intern` in this MVP) using short practical tasks across four skills (**Java Fundamentals**, **Object-Oriented Programming**, **SQL & Relational Queries**, and **Basic Data Structures**). It separates skills into **Demonstrated** (`>= 75%`), **Needs Improvement** (`< 75%`), and **Untested** (`0` tasks attempted), then recommends targeted practice drills and tracks multi-attempt progress.

## Tech Stack
- **Frontend**: React 19 + React Router + Vite (`frontend/`)
- **Backend**: Java 21 + Spring Boot 3.4 (`backend/`) with Maven Wrapper (`mvnw.cmd`)
- **Database**: MySQL 8 (`mysql` profile) + H2 in MySQL compatibility mode (`dev` profile, zero setup)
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
│           ├── application-dev.yml
│           ├── application-mysql.yml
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
    └── schema.sql            # Standalone MySQL 8 / H2 schema reference
```

## Quick Start (Zero-Setup `dev` Mode)

### 1. Start the Backend (Port `8080`)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
- Runs with the `dev` profile (H2 in-memory MySQL mode).
- Automatically creates tables (`schema.sql`), seeds the role/skills (`data.sql`), loads 20 questions (`seed/questions.json`), and creates demo accounts.

### 2. Start the Frontend (Port `5173`)
```powershell
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173` in your browser and click **One-Click Demo Student Login** (`student@skillgap.edu` / `student123`), or register a new student account.

## Switching to Local MySQL 8 (XAMPP / MySQL Workbench)
1. Ensure MySQL Server is running on `localhost:3306`.
2. Run the backend with the `mysql` profile (creates `skillgap_simulator` automatically if missing):
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=mysql
   ```
   Set `MYSQL_USER` / `MYSQL_PASSWORD` environment variables if your MySQL credentials differ from `root` with an empty password.

## Running Backend Tests
```powershell
cd backend
.\mvnw.cmd test
```
