# HintCoach

A Chrome extension that gives step-by-step LeetCode hints **without revealing the solution**.

> Status: Week 0 (setup). Store link, demo GIF and architecture diagram come later.

## Repo layout
```
extension/   WXT + React + TypeScript (Chrome side panel, Manifest V3)
backend/     Java 21 + Spring Boot 4 + PostgreSQL + Flyway
docs/        privacy policy (GitHub Pages)
```

## Run locally (Windows)

**Requirements:** Git, Node 20, Java 21, Docker Desktop.

### 1. Database
```powershell
docker compose up -d          # starts Postgres on localhost:5432
```

### 2. Backend
```powershell
cd backend
.\mvnw.cmd spring-boot:run    # http://localhost:8080/actuator/health
```
Flyway creates the tables on first start (`src/main/resources/db/migration`).

### 3. Extension
```powershell
cd extension
npm install
npm run dev                   # opens Chrome with the extension loaded
```
Then open any `https://leetcode.com/problems/<slug>/` page and click the HintCoach icon.

## Secrets
Copy `.env.example` to `.env`. Never commit `.env`. The Gemini key lives **only** on the backend.
