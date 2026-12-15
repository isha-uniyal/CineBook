# CineBook – Java Movie Ticket Booking System
**Academic Project: 3rd-Semester BTech Computer Science & Engineering**

---

## 1. Project Introduction

**CineBook** is an enterprise-grade, console-based Movie Ticket Booking Application developed in pure Core Java and JDBC with MySQL. It is built strictly using fundamental Computer Science principles, Object-Oriented Programming (OOP) paradigms, the Java Collections Framework, robust Exception Handling, and ACID-compliant relational transactions without reliance on external frameworks like Spring Boot or Hibernate.

Designed for an academic demonstration and technical viva, CineBook features a clean four-layer separation of concerns, multi-seat atomic reservations, a dynamic 2D terminal seat layout, automated 100% pre-showtime refunds with historical seat preservation, and real-time executive sales analytics.

---

## 2. Technology Stack & Environment

| Technology / Component | Version / Specification | Usage / Purpose |
|---|---|---|
| **Programming Language** | Java SE (JDK 17 / JDK 21 compatible) | Core language, OOP, Collections, Multi-threading, Streams/Lambdas |
| **Database Management System** | MySQL Server 8.0+ (InnoDB Engine) | Relational storage, ACID transactions, Foreign Keys, Unique constraints |
| **Database Driver** | MySQL Connector/J (`mysql-connector-j-9.2.0.jar`) | JDBC implementation for database communication |
| **User Interface** | Console / Terminal (Standard I/O) | Text-based menus, ANSI-formatted 2D seat matrix, dynamic prompts |
| **Build & Execution Tools** | Windows Batch (`build.bat`, `run.bat`) / Maven (`pom.xml`) | Compilation, classpath configuration, and test automation |
| **Architectural Pattern** | 4-Layer Architecture | Presentation Layer → Service Layer → DAO Layer → Database |

---

## 3. Project Status & Roadmap

All development phases are 100% complete and fully verified by a comprehensive master test suite:

- [x] **Phase 1: Project Setup & Scaffolding** (Clean packages, configuration loading, build scripts, welcome menu).
- [x] **Phase 2: OOP Models & Core Foundations** (Encapsulation, Inheritance, Polymorphism, Comparable/Comparator, 10/10 tests passed).
- [x] **Phase 3: Database & JDBC Integration** (`cinebook_db` schema, constraints, DAOs with PreparedStatements, 11/11 tests passed).
- [x] **Phase 4: Movie Management, Show Management & Customer Workflows** (Full Admin/Customer workflows, schedule overlap detection, SHA-256 RBAC, 27/27 tests passed).
- [x] **Phase 5: Seat Selection & Booking Engine** (2D matrix layout, real-time MySQL seat availability, atomic JDBC transactions with rollback, 30/30 tests passed).
- [x] **Phase 6: Ticket Cancellation, Refund Management & Administrative Sales Reports** (100% refund policy before showtime, atomic row-locked cancellation with seat release, historical seat preservation via UNION ALL, executive KPIs, movie sales, show occupancy, and date-range reporting, 33/33 tests passed).
- [x] **Phase 7: Final Integration, Code Audit, Testing & Project Finalization** (Four-layer code audit, multi-threaded concurrency race condition testing, relational cascade safety, master 20-step lifecycle test, and full 146-test regression suite, 35/35 tests passed).

---

## 4. Architectural Overview

CineBook strictly adheres to a **Four-Layer Architecture** with unidirectional dependencies:

```text
+-------------------------------------------------------------------------+
|                        PRESENTATION LAYER                               |
|          Main.java  |  ConsoleHelper.java  |  Displayable.java          |
|  - Console menus, user prompts, input reading, table formatting         |
|  - Zero SQL statements, zero business rule calculations                 |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|                          SERVICE LAYER                                  |
|   CustomerService | MovieService | ShowService | BookingService | ...   |
|  - Business rules, validations, scheduling conflict checks             |
|  - Financial precision calculations, refund policies                    |
|  - Zero direct JDBC statements, zero Scanner console I/O                |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|                     DATA ACCESS OBJECT (DAO) LAYER                      |
|     CustomerDAO | MovieDAO | ShowDAO | BookingDAO | ReportDAO | DBConn  |
|  - Pure JDBC: PreparedStatement, ResultSet, transactions               |
|  - Connection acquisition and release via try-with-resources            |
|  - Zero console printing (System.out), returns Domain Entities/DTOs     |
+-------------------------------------------------------------------------+
                                    |
                                    v
+-------------------------------------------------------------------------+
|                         DATABASE LAYER                                  |
|                         MySQL 8.0 (InnoDB)                              |
|   users | movies | shows | bookings | booking_seats | cancelled_seats   |
|  - Foreign key constraints, unique indexes (uk_show_seat), row locks    |
+-------------------------------------------------------------------------+
```

---

## 5. Complete Project Directory Layout

```text
cinebook1/
├── bin/                                      # Compiled bytecode (.class files)
├── database/
│   ├── cinebook.sql                          # Complete master database schema and seed data
│   └── phase6_migration.sql                  # Incremental schema migration script
├── lib/
│   └── mysql-connector-j.jar                 # MySQL Connector/J JDBC Driver (v9.2.0)
├── src/
│   ├── main/
│   │   └── Main.java                         # Application entry point & role-based menu loops
│   ├── model/
│   │   ├── User.java                         # Abstract base class for system users
│   │   ├── Customer.java                     # Customer domain model (extends User)
│   │   ├── Admin.java                        # Administrator domain model (extends User)
│   │   ├── Movie.java                        # Movie domain model (implements Comparable)
│   │   ├── Show.java                         # Screening schedule domain model
│   │   ├── Booking.java                      # Ticket booking domain model
│   │   ├── BookingSeat.java                  # Individual seat reservation model
│   │   ├── Displayable.java                  # Common interface for console-printable entities
│   │   ├── SalesReportKPI.java               # Executive KPI data transfer object (DTO)
│   │   ├── MovieSalesReport.java             # Movie-wise sales aggregation DTO
│   │   ├── ShowOccupancyReport.java          # Show occupancy and capacity analysis DTO
│   │   └── DailySalesReport.java             # Date-wise revenue and refund analysis DTO
│   ├── service/
│   │   ├── CustomerService.java              # Customer registration, authentication, RBAC
│   │   ├── MovieService.java                 # Movie catalog management & sorting logic
│   │   ├── ShowService.java                  # Screening scheduling & conflict detection
│   │   ├── BookingService.java               # Reservation orchestration & cancellation rules
│   │   ├── SeatService.java                  # 2D matrix layout generator & seat parsing
│   │   └── ReportService.java                # Financial summaries & occupancy calculations
│   ├── database/
│   │   ├── DBConnection.java                 # Centralized JDBC connection factory (db.properties)
│   │   ├── CustomerDAO.java                  # User & authentication database operations
│   │   ├── MovieDAO.java                     # Movie persistence & search queries
│   │   ├── ShowDAO.java                      # Show screening queries & schedule lookups
│   │   ├── BookingDAO.java                   # Transactional booking, row locks & seat release
│   │   └── ReportDAO.java                    # Analytical queries, aggregations, GROUP BY
│   ├── util/
│   │   ├── InputValidator.java               # Regex patterns (Email, Seat, Date, Time)
│   │   ├── ConsoleHelper.java                # Console UI banners, tables, and input scanners
│   │   └── MovieComparators.java             # Comparator strategies (Rating, Price, Duration)
│   └── test/
│       ├── ModelTest.java                    # Phase 2 OOP & model verification suite (10 tests)
│       ├── DatabaseTest.java                 # Phase 3 JDBC & database constraints suite (11 tests)
│       ├── Phase4Test.java                   # Phase 4 Movie/Show/Auth integration suite (27 tests)
│       ├── Phase5Test.java                   # Phase 5 Seat selection & booking suite (30 tests)
│       ├── Phase6Test.java                   # Phase 6 Cancellation, refunds & reports suite (33 tests)
│       └── Phase7Test.java                   # Phase 7 Concurrency & master lifecycle suite (35 tests)
├── build.bat                                 # Windows batch compilation script
├── run.bat                                   # Windows batch execution script
├── db.properties                             # External database configuration file
├── pom.xml                                   # Maven configuration file
├── README.md                                 # Project documentation
├── CINEBOOK_FINAL_PROJECT_REPORT.md          # Comprehensive academic project report
├── CINEBOOK_FINAL_VIVA_PREPARATION.md        # Comprehensive viva Q&A and demo guide
├── CINEBOOK_FINAL_FEATURE_CHECKLIST.md       # Feature verification status matrix
├── PHASE_7_IMPLEMENTATION_REPORT.md          # Phase 7 audit, testing & implementation report
└── PHASE_7_VIVA_NOTES.md                     # Phase 7 technical decisions & viva defense notes
```

---

## 6. Database Setup Instructions

### Prerequisites
- MySQL Server 8.0+ running on `localhost:3306`.
- A MySQL user with administrative privileges (e.g., `root`).

### Step 1: Execute Master Database Script
Open MySQL Workbench, MySQL Command Line Client, or terminal, and run:
```sql
SOURCE d:/Projects/cinebook1/database/cinebook.sql;
```
This script will:
1. Create `cinebook_db` with `utf8mb4` character set.
2. Create all 6 relational tables: `users`, `movies`, `shows`, `bookings`, `booking_seats`, and `cancelled_booking_seats`.
3. Set up primary keys, foreign keys, check constraints, and unique constraints (`uk_show_seat`).
4. Seed default admin, customer, catalog movies, and screening schedules.

### Step 2: Configure Database Credentials
Edit `db.properties` in the project root:
```properties
db.url=jdbc:mysql://localhost:3306/cinebook_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
db.user=root
db.password=YOUR_MYSQL_PASSWORD
```
> [!NOTE]
> Database credentials are never hardcoded in Java source files. If your password changes, simply update `db.properties` without recompiling the application.

---

## 7. How to Compile and Run

### Option A: Using Windows Batch Scripts
- **Compile**: Double-click `build.bat` or run in terminal:
  ```cmd
  build.bat
  ```
- **Run Application**: Double-click `run.bat` or run in terminal:
  ```cmd
  run.bat
  ```

### Option B: Using Command Prompt / PowerShell
1. **Compile all Java packages**:
   ```cmd
   javac -cp "lib/mysql-connector-j.jar;bin" -d bin src/model/*.java src/database/*.java src/service/*.java src/util/*.java src/main/*.java src/test/*.java
   ```
2. **Execute the CineBook Application**:
   ```cmd
   java -cp "lib/mysql-connector-j.jar;bin" main.Main
   ```

---

## 8. Automated Testing & Verification Suite

CineBook includes **6 automated test suites** containing **146 cumulative test scenarios** covering unit logic, database constraints, business workflows, financial calculations, multi-threaded concurrency, and relational cascade safeguards:

| Test Suite Class | Phase Verified | Scenarios | Focus & Test Coverage |
|---|---|:---:|---|
| `test.ModelTest` | Phase 2 | 10 | Encapsulation, Polymorphism, Inheritance, Comparable/Comparator |
| `test.DatabaseTest` | Phase 3 | 11 | DBConnection, CRUD DAOs, Foreign Keys, Unique Seat Constraints |
| `test.Phase4Test` | Phase 4 | 27 | Movie/Show Management, Conflict Detection, RBAC, Customer Reg/Login |
| `test.Phase5Test` | Phase 5 | 30 | 2D Seat Matrix, Atomic Booking Transactions, JDBC Rollback Safety |
| `test.Phase6Test` | Phase 6 | 33 | 100% Refunds, Seat Release & Archival, Executive Analytics & KPIs |
| `test.Phase7Test` | Phase 7 | 35 | Master 20-step lifecycle, Concurrency Race Conditions, Cascade checks |
| **TOTAL** | **Phases 1–7** | **146** | **100% Pass Rate (0 Failures, Zero Regressions)** |

### Running the Test Suites:
```cmd
# Run Master Phase 7 Integration & Concurrency Suite (35 tests):
java -cp "lib/mysql-connector-j.jar;bin" test.Phase7Test

# Run Full Regression Test Suite (111 tests):
java -cp "lib/mysql-connector-j.jar;bin" test.Phase6Test
java -cp "lib/mysql-connector-j.jar;bin" test.Phase5Test
java -cp "lib/mysql-connector-j.jar;bin" test.Phase4Test
java -cp "lib/mysql-connector-j.jar;bin" test.DatabaseTest
java -cp "lib/mysql-connector-j.jar;bin" test.ModelTest
```

---

## 9. Default System Credentials

For university demonstration and immediate testing, the database seed provides the following pre-configured accounts:

| Role | Email Address | Password | Permissions |
|---|---|---|---|
| **Administrator** | `admin@cinebook.com` | `admin123` | Full access: Movie/Show CRUD, Global Bookings, Sales & Occupancy Reports |
| **Customer** | `demo@cinebook.com` | `demo123` | Customer portal: Movie browsing, Seat Booking, Booking History, Ticket Cancellation |

---

## 10. Known System Limitations & Future Scope

In accordance with academic integrity and rigorous software engineering standards, the following technical trade-offs in CineBook are documented:

1. **Password Hashing Scheme**:
   - *Current Implementation*: Standard SHA-256 cryptographic digest without salt.
   - *Limitation*: Vulnerable to pre-computed rainbow table lookups and high-speed GPU dictionary attacks if database hashes are leaked.
   - *Production Recommendation*: Upgrade to a slow, salted, memory-hard key derivation function such as PBKDF2 with HMAC-SHA512, bcrypt, or Argon2id.

2. **Simulated Payment Gateway**:
   - *Current Implementation*: Console-simulated payment flow with mock confirmation and 100% simulated instant refunds.
   - *Limitation*: No integration with real third-party financial aggregators (e.g., Razorpay, Stripe).
   - *Production Recommendation*: Integrate asynchronous webhooks with two-phase commit payment authorization.

3. **Concurrency & Distributed Scale**:
   - *Current Implementation*: Relies on MySQL InnoDB row-level locking (`SELECT ... FOR UPDATE`) and composite unique constraints (`uk_show_seat`).
   - *Limitation*: Highly effective for single-database instances, but may cause lock contention under extreme high-volume flash sales.
   - *Production Recommendation*: Introduce an in-memory distributed cache (e.g., Redis) with short-lived TTL seat locks (temporary 10-minute cart reservation).

4. **Relational Deletion Policy**:
   - *Current Implementation*: MySQL foreign keys have `ON DELETE CASCADE`, but application services (`MovieService`, `ShowService`) actively intercept and block deletion of entities with confirmed bookings.
   - *Production Recommendation*: Transition database schema to `ON DELETE RESTRICT` or implement a `is_active` soft-delete flag to ensure historical audit data can never be accidentally orphaned.
