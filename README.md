# Chinook Security & Privacy by Design - Final Project

Tested only on Linux (Arch).

## Structure
- backend/ (Java REST API + SQLite)
- frontend/ (static HTML/CSS/JS served by nginx)
- Chinook_Sqlite.sqlite (database)

## Notes
- Backend uses JWT auth with 5-minute expiry; manager users can refresh tokens.
- Default employee password is Jo5hu4! and must be changed at first login.

## Run with Docker
From the project root:

```bash
sudo docker compose up --build
```

Open:
- Frontend: http://localhost:8000
- Backend health: http://localhost:8080/api/health

Stop and remove containers:

```bash
sudo docker compose down
```
