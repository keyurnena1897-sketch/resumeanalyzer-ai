# PrepLine — AI Resume Analyzer & Improvement Platform

PrepLine is a Spring Boot 3 / Java 17 monolith that uploads PDF or DOCX resumes, extracts text, evaluates ATS readiness, retrieves current source-linked job opportunities, creates an upgraded ATS-safe PDF, generates an interview revision guide, and surfaces role-relevant current-affairs briefs. The UI is served with Thymeleaf at **http://localhost:9090**.

## Prerequisites

- Java 17+
- Maven 3.9+
- MySQL 8+
- A Cohere API key (resume analysis, career profile, and PDF generation)
- A RapidAPI JSearch key (real current job listings and apply URLs)
- A GNews API key (role-relevant current-affairs learning briefs)

## 1. Create/configure MySQL

The default URL automatically attempts to create `prepline`:

```sql
CREATE DATABASE prepline CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Either edit `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/prepline?useSSL=false&serverTimezone=UTC
spring.datasource.username=YOUR_MYSQL_USER
spring.datasource.password=YOUR_MYSQL_PASSWORD
```

or export environment variables before starting:

```bash
export DB_URL='jdbc:mysql://localhost:3306/prepline?useSSL=false&serverTimezone=UTC'
export DB_USERNAME='root'
export DB_PASSWORD='your_password'
```

Hibernate is configured with `spring.jpa.hibernate.ddl-auto=update`, so tables are created/updated automatically at startup.

## 2. Add the Cohere and JSearch keys

Never hardcode keys. Export both in your shell:

```bash
export COHERE_API_KEY='your_cohere_api_key'
export RAPIDAPI_KEY='your_rapidapi_jsearch_key'
export GNEWS_API_KEY='your_gnews_api_key'

# RapidAPI: subscribe to the free JSearch Basic plan before using RAPIDAPI_KEY.
```

Optional Cohere model override:

```bash
export COHERE_MODEL='command-a-03-2025'
```

Cohere handles resume analysis, career-profile extraction, the interview revision PDF, and upgraded-PDF content. JSearch via RapidAPI is the source of current job listings and application URLs. GNews provides role-relevant current-affairs briefs. This separation is deliberate: an LLM must not invent live vacancies or current news.

Cohere trial keys are rate-limited, not unlimited. The app pauses Cohere briefly on an HTTP `429`; production traffic should use an appropriate Cohere production plan. JSearch/RapidAPI also has its own plan quota.

The default job-search location is `Ahmedabad, Gujarat, India and Remote India`; override it in the dashboard per search or with:

```bash
export JOB_DEFAULT_LOCATION='India and Remote'
```

## 3. Run locally on port 9090

```bash
mvn spring-boot:run
```

Open [http://localhost:9090](http://localhost:9090). Create an account from the dashboard, then upload a `.pdf` or `.docx` resume. Resume, job, and application data persists in MySQL. The active dashboard workspace is also cached in browser local storage, so it renders immediately after a normal refresh before the API rehydrates it from MySQL.

## 4. Run with Docker (recommended for deployment)

Install Docker Desktop, then copy `.env.example` to `.env` and fill in the MySQL passwords, Cohere, RapidAPI, GNews, and JWT values:

```bash
cp .env.example .env
# edit .env with your real keys and strong passwords

docker compose up --build -d
```

Docker starts both the Spring Boot app and a persistent MySQL 8.4 database. Open:

```text
http://localhost:9090
```

Useful commands:

```bash
docker compose logs -f app
docker compose ps
docker compose down
```

`docker compose down` stops containers but preserves the named MySQL volume. To intentionally delete all local data, use `docker compose down -v`.

## Architecture and functional requirements implemented

- **Monolith:** one Spring Boot 3 application on Java 17, with controller → service → repository layers and JPA-managed MySQL tables.
- **Security:** stateless Spring Security authentication with JJWT 0.12.6 Bearer tokens, BCrypt passwords, account registration, and ownership checks on every resume and quiz resource.
- **UI:** exactly two Thymeleaf master views (`layout.html` for the global shell/navigation/theme and `dashboard.html` for the unified product UI). Styling and stateful Vanilla JS are served from `static/`; Tailwind uses its CDN script.
- **Resume workflow:** multipart PDF/DOCX validation and text extraction (PDFBox/Apache POI), deterministic ATS scoring, action-verb/section/keyword guidance, plus a Cohere structured-output enhancement path. The user can download a clean, ATS-safe, fact-preserving optimized PDF after analysis.
- **Automatic career profile:** Cohere extracts the candidate’s real profession, industry, and demonstrated skills. The manual Job Description / Keyword Matcher, gap panel, and 30-day roadmap have been removed.
- **Live opportunity finder:** JSearch via RapidAPI retrieves current job listings and application URLs only for the Cohere-derived career profile; a conservative evidence-token filter rejects cross-domain collisions such as showing a frontend role to a pharmaceutical candidate. Portal searches are generated only after a career role is available.
- **Knowledge news pack:** GNews retrieves current articles using the analysed profession and industry. PrepLine exposes no article URLs; it presents concise in-app summaries and highlighted takeaways only, so candidates can revise current affairs relevant to their career.
- **Interview pack:** Cohere creates a downloadable one-time interview revision PDF and resume-specific MCQ practice sets. Questions are generated only from the role, processes, skills, education, and responsibilities in the active resume.
- **Application pack:** candidates can save verified live jobs and manage Saved, Applied, Interview, Offer, and Rejected status locally in PrepLine. No additional API key is required.
- **Data model:** `app_users`, `resumes`, `resume_suggestions`, `job_recommendations`, and `job_applications` are used by the active product features. Resume deletion also removes its saved job recommendations and historical quiz records from earlier product versions.
- **Validation/error handling:** DTO Bean Validation, upload limits, ownership checks, JSON API error responses, and meaningful client messages are included.

## API authentication

`POST /api/auth/register` and `POST /api/auth/login` return a JWT. All application APIs other than auth require `Authorization: Bearer <token>`. The dashboard JavaScript manages this token in browser local storage.

## Main API routes

- `POST /api/resumes/upload` — multipart `resume` and optional `jobLocation`
- `GET /api/resumes`, `GET /api/resumes/{id}`, `DELETE /api/resumes/{id}`
- `GET /api/resumes/{id}/upgrade/download` — secure upgraded `.pdf` download
- `GET /api/resumes/{id}/interview-revision/download` — resume-grounded interview revision PDF
- `GET /api/jobs/resumes/{id}` and `POST /api/jobs/resumes/{id}/refresh` — live JSearch job status/results
- `GET /api/news/resumes/{id}` and `POST /api/news/resumes/{id}/refresh` — cached or freshly generated role-based GNews summaries without article links
- `GET/POST/PATCH/DELETE /api/applications` — local application tracker
- `GET /api/dashboard/summary` — ATS, history, and practice analytics
- `POST /api/quizzes/generate`, `GET /api/quizzes/{batch}`, `POST /api/quizzes/{batch}/submit` — resume-specific MCQ practice
