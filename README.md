# DevConnect

DevConnect is a local-first professional networking platform for developers.
It combines a Java REST API with a lightweight, static web frontend and is
currently intended for local development.

## Project goals

The project provides a place for developers to create an identity, discover
other programmers, and build professional connections. The current work
focuses on authentication, user profiles, and following relationships. The
backend and frontend are kept in separate directories.

## Implemented

- User registration and login with password hashing and JWT authentication.
- Protected frontend pages and client-side logout.
- User profile pages with biography and follower/following counts.
- Search for users by username or display name, with pagination.
- Follow and unfollow users, including self-follow and duplicate protections.
- Profile editing and local profile-image upload, replacement, and removal.
- Responsive navigation and separate frontend pages for Feed, Explore, Profile,
  Communities, Messages, Notifications, and Settings.
- Local CORS configuration for the frontend development origins.

## In development

The frontend includes page shells for Feed, Communities, Messages, Notifications,
and Settings, but the backend does not yet provide APIs for posts, likes,
comments, communities, direct messages, or notifications. Those screens do not
simulate or persist this data. Technologies/skills on profiles are not currently
stored by the backend.

## Technology

### Backend

- Java 21 and Spring Boot 4.2
- Spring MVC, Spring Data JPA, Spring Security, Bean Validation
- JWT bearer authentication (HS256) and BCrypt password hashing
- MySQL or compatible MariaDB, with Flyway schema migrations
- Maven Wrapper; H2 for automated tests
- Local filesystem storage for profile images

### Frontend

- HTML, CSS, and vanilla JavaScript
- Python 3's static HTTP server for local development
- No Node.js, `package.json`, frontend build step, or frontend runtime
  dependencies are required.

## Architecture

The backend exposes REST endpoints. Controllers handle HTTP requests, services
implement business rules, repositories access the database, and DTOs define API
responses. Spring Security validates bearer tokens; Flyway manages schema
changes. Profile images are stored on disk, while only their generated keys are
stored in MySQL.

The frontend is a static multi-page application. Shared API/session handling is
in `js/api.js`, local API configuration is in `js/config.js`, and protected
navigation is built by `js/app-shell.js`.

## Repository layout

```text
.
├── DevConnect/                         # Spring Boot backend
│   ├── .env.example                    # Safe local configuration template
│   ├── pom.xml
│   ├── mvnw
│   └── src/
│       ├── main/java/back/             # Controllers, DTOs, models, services, security
│       ├── main/java/com/devconnect/   # Spring Boot application entry point
│       ├── main/resources/
│       │   ├── application.properties
│       │   └── db/migration/           # Flyway migrations
│       └── test/                       # Backend tests (H2)
└── DevConnect-atualizado/
    └── DevConnect/                     # Static frontend
        ├── index.html
        ├── login/
        ├── register/
        ├── feed/
        ├── explore/
        ├── profile/
        ├── communities/
        ├── messages/
        ├── notifications/
        ├── settings/
        ├── home/                       # Legacy route to the Feed
        ├── css/
        └── js/
```

## Prerequisites

- Java 21
- MySQL 8+ or a compatible MariaDB installation
- Python 3 to serve the frontend
- OpenSSL to generate a local JWT signing secret

Maven is not required separately when using the included Maven Wrapper. Node.js
is not required.

## Local setup

### 1. Create a database

Start the local MySQL/MariaDB service, then create a development database and
user. Replace the placeholder password locally; do not commit it:

```sql
CREATE DATABASE devconnect_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
CREATE USER 'devconnect'@'localhost' IDENTIFIED BY 'YOUR_LOCAL_PASSWORD';
GRANT ALL PRIVILEGES ON devconnect_db.* TO 'devconnect'@'localhost';
```

The default JDBC URL in the backend uses MariaDB's driver:
`jdbc:mariadb://localhost:3306/devconnect_db`. For MySQL, set
`DB_URL=jdbc:mysql://localhost:3306/devconnect_db` in the local environment.
Flyway applies the schema migrations automatically when the backend starts.

### 2. Configure the backend

From the repository root:

```bash
cp DevConnect/.env.example DevConnect/.env
openssl rand -base64 32
```

Put the generated value in `JWT_SECRET` in `DevConnect/.env`, and set
`DB_PASSWORD` to the local database user's password. The `.env` file is ignored
by Git. The backend imports it when run from its module directory.

Available settings include:

| Variable | Purpose | Default |
| --- | --- | --- |
| `DB_URL` | JDBC database URL | `jdbc:mariadb://localhost:3306/devconnect_db` |
| `DB_USERNAME` | Database user | `devconnect` |
| `DB_PASSWORD` | Database password | Set locally |
| `JWT_SECRET` | HS256 signing secret (at least 32 bytes) | Set locally |
| `JWT_EXPIRATION` | Token lifetime in milliseconds | `3600000` |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `AVATAR_STORAGE_DIR` | Local avatar storage directory | `./uploads/avatars` |

Do not use the test signing key from test resources outside automated tests.

### 3. Run and test the backend

```bash
cd DevConnect
./mvnw test
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080`. The health endpoint is
`http://localhost:8080/actuator/health`. Tests use H2 and do not require a
running MySQL service; starting the application does require the configured
database.

### 4. Run the frontend

In another terminal, from the repository root:

```bash
cd DevConnect-atualizado/DevConnect
python3 -m http.server 5500
```

Open `http://localhost:5500`. The frontend API base URL is currently
`http://localhost:8080`, defined in `DevConnect-atualizado/DevConnect/js/config.js`.
The backend CORS configuration allows local origins on ports 5500, 3000, and
5173. No deployment or production hosting is configured.

Profile images are saved under `DevConnect/uploads/avatars/` by default. This
directory is local user data and is excluded from Git.

## API endpoints

Authentication endpoints:

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Register with `nome`, `nickname`, `email`, and `senha` |
| `POST` | `/api/auth/login` | Sign in with `email` and `password`; returns a bearer token |
| `GET` | `/api/auth/me` | Return the authenticated user's basic data |

User and profile endpoints (JWT required except public avatar retrieval):

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/users/me` | Get the authenticated user's profile |
| `PUT` | `/api/users/me/profile` | Update `nome`, `nickname`, and `bio` |
| `GET` | `/api/users/search?query=...&page=0&size=20` | Search public users with pagination |
| `GET` | `/api/users/{id}/profile` | Get another user's profile |
| `POST` | `/api/users/{id}/follow` | Follow a user |
| `DELETE` | `/api/users/{id}/follow` | Unfollow a user |
| `GET` | `/api/users/{id}/followers?page=0&size=20` | List followers |
| `GET` | `/api/users/{id}/following?page=0&size=20` | List followed users |
| `POST` | `/api/users/me/avatar` | Upload an image as multipart field `file` |
| `DELETE` | `/api/users/me/avatar` | Remove the current user's image |
| `GET` | `/api/users/{id}/avatar` | Retrieve a public profile image |

User list endpoints accept `page` (zero-based) and `size` (maximum 50). Avatar
uploads accept JPEG, PNG, or WebP up to 5 MB.

## Authentication and security

After login, the API returns an access token. Send it on protected requests as
`Authorization: Bearer <accessToken>`. The frontend stores the token in browser
storage and clears it on logout or when the token is rejected. There is no
backend logout endpoint; logout removes the local browser session.

Passwords are stored as BCrypt hashes. Never commit `.env` files, database
credentials, signing keys, tokens, logs, or uploaded user files. The committed
`.env.example` contains placeholders only.

## Contributing

1. Create a focused branch for your change.
2. Keep backend and frontend changes in their respective directories.
3. Run `cd DevConnect && ./mvnw test` for backend changes.
4. Do not commit credentials, local database files, logs, or uploads.
5. Describe behavior changes and any new configuration in your pull request.

## License

No license has been defined for this project yet.
