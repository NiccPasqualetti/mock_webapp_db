Backend (Java + SQLite)

- Uses SparkJava for REST endpoints and SQLite for data.
- JWT-based auth with 5-minute expiry.
- Default employee password: Jo5hu4! (stored as bcrypt hashes).

Run (requires Maven and JDK 17):
- mvn -q -f backend/pom.xml package
- CHINOOK_DB_PATH=../Chinook_Sqlite.sqlite JWT_SECRET=change-me java -jar backend/target/spd-chinook-1.0.0.jar

Endpoints:
- POST /api/auth/login { employeeId, password }
- POST /api/auth/change-password { oldPassword, newPassword }
- POST /api/auth/refresh (manager only)
- GET /api/customers?name=&city=&country=
