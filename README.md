cat > README.md << 'EOF'
# 📚 Collecta — Personal Collection Manager

> Catalog, organize, and showcase anything you love — books, films, music, games, collectibles.

---

## 🛠️ Stack

| Layer | Tech |
|---|---|
| Backend | Java 21 · Spring Boot 3.3 · Spring Security · Flyway |
| Frontend | Angular 18 · TypeScript · Tailwind · Angular Material |
| Database | PostgreSQL 16 (JSONB, pg_trgm, full-text) |
| Cloud | AWS (ECS Fargate, RDS, S3, CloudFront, Cognito, SQS, EventBridge, SES) |
| IaC | Terraform |
| CI/CD | GitHub Actions |

---

## 🚀 Quick start (local)

```bash
# Prerequisites: Docker, Java 21, Node 20, Maven
docker compose up -d
cd backend && ./mvnw spring-boot:run
cd frontend && npm install && npm start

