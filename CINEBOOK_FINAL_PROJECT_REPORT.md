# CINEBOOK: CONSOLE-BASED MOVIE TICKET BOOKING SYSTEM
## Comprehensive Final Academic Project Report

**Degree / Program:** Bachelor of Technology (B.Tech) in Computer Science & Engineering  
**Academic Level:** 3rd Semester  
**Course Code & Title:** CS201 – Advanced Object-Oriented Programming with Java  
**Project Title:** CineBook – Console-Based Movie Ticket Booking System  
**Implementation Technology:** Pure Core Java (JDK 17/21), JDBC, MySQL 8.0+  
**Submission Date:** November 2026  

---

## 1. ABSTRACT

Modern cinema ticketing workflows demand strict relational consistency, data isolation, atomic transaction handling, and intuitive customer and administrative operations. **CineBook** is an enterprise-grade, console-based Movie Ticket Booking Application developed strictly using Core Java, the Java Collections Framework, robust Exception Handling, and JDBC database persistence with MySQL.

To ensure pure architectural clarity, CineBook completely eschews heavyweight enterprise frameworks (such as Spring Boot, Hibernate, or JPA) and web layers in favor of a clean, decoupled **Four-Layer Architecture** (Presentation → Service → Data Access Object → Relational Database). The application provides end-to-end cinema workflows including multi-role authentication (Customer vs. Administrator), dynamic movie catalog browsing with multiple sorting strategies, schedule conflict detection for auditoriums, interactive 2D console seat matrix rendering, multi-seat atomic reservations with financial precision (`BigDecimal`), real-time seat availability, cancellation with 100% pre-showtime refunds, historical seat preservation through relational table splitting (`booking_seats` and `cancelled_booking_seats`), and multi-dimensional executive sales analytics.

The robustness of the system is validated by an automated test suite comprising **146 test scenarios** across 6 testing suites, achieving a 100% pass rate. Multi-threaded race condition tests confirm that CineBook completely prevents double-booking anomalies even under simultaneous sub-millisecond concurrent attempts. This report documents the architecture, database design, object-oriented principles, algorithms, concurrency mitigations, test results, and production considerations of the finalized system.

---

## 2. INTRODUCTION & BACKGROUND

Cinema reservation applications are classic distributed transaction systems where multiple clients simultaneously compete for finite, shared, and discrete physical resources (theater seats). Historically, simple educational console projects often store application state in volatile in-memory collections or flat text files. While suitable for basic procedural exercises, such designs fail to address critical real-world computer science challenges:
1. **Concurrency and Race Conditions**: What happens when two users attempt to purchase the exact same seat at the identical millisecond?
2. **Transaction Atomicity**: If a network failure occurs after charging a customer but before reserving all seats in an auditorium, how is the state rolled back?
3. **Data Integrity & Normalization**: How are duplicate emails, overlapping auditorium schedules, and orphaned child records prevented?

**CineBook** was engineered to solve these exact engineering challenges within the rigorous scope of a 3rd-semester B.Tech Computer Science curriculum. By utilizing raw JDBC with MySQL InnoDB, CineBook provides students and examiners with full transparency into database connections, transaction demarcation (`setAutoCommit(false)`, `commit()`, `rollback()`), row-level locking (`SELECT ... FOR UPDATE`), and foreign key cascade boundaries.

---

## 3. PROBLEM STATEMENT & OBJECTIVES

### 3.1 Problem Statement
Manual or file-based movie reservation workflows suffer from high data redundancy, inability to handle simultaneous reservations, lack of real-time seat matrix visualization, financial rounding inaccuracies, and absence of reliable historical records for cancelled bookings. Furthermore, web-based starter templates frequently hide relational database mechanics behind ORM magic, depriving computer science students of understanding low-level ACID transaction fundamentals.

### 3.2 Objectives
The primary objectives of the CineBook project are:
1. **Architectural Decoupling**: Implement a strictly separated four-layer architecture with unidirectional dependencies and zero leaky abstractions (no SQL in UI or Service; no terminal I/O in DAOs).
2. **Object-Oriented Integrity**: Demonstrate comprehensive OOP concepts including Encapsulation, Constructor Overloading, Abstraction, Inheritance, Method Overriding, Runtime Polymorphism, and Interface Polymorphism.
3. **Relational Schema Design**: Design a normalized (3NF) relational database schema in MySQL supporting users, movies, screening schedules, bookings, and active/cancelled seat allocations.
4. **Interactive Seat Matrix Engine**: Develop a dynamic algorithm that translates physical theater capacity into a 2D alphanumeric matrix (`A1`, `B2`, etc.) with real-time seat occupancy markers (`[X]` vs `[ ]`).
5. **ACID Transaction Management**: Guarantee atomic commits and defensive rollbacks across multi-table booking and cancellation operations.
6. **Concurrency Protection**: Prevent double-booking race conditions through composite database unique constraints and pessimistic locking.
7. **Business & Financial Reporting**: Provide administrative executive KPIs, movie-wise sales aggregation, auditorium occupancy percentages, and date-range revenue analysis.

---

## 4. SYSTEM REQUIREMENTS SPECIFICATION

### 4.1 Functional Requirements (FR)
- **FR1: User Registration & Authentication**: Customers can self-register with unique email validation and minimum 6-character password security. System supports distinct role-based logins for Customers and Administrators.
- **FR2: Movie Catalog Management**: Administrators can add, view, update, and delete movies. Customers can browse movies, search by title keyword, and filter by genre. Movies can be dynamically sorted by title (natural order), rating, ticket price, or duration.
- **FR3: Show Scheduling & Conflict Prevention**: Administrators can schedule shows specifying movie ID, date, time, screen number, total seats, and price. The system automatically detects and blocks schedule overlaps on the same screen.
- **FR4: Interactive Seat Selection**: Customers can inspect a visual 2D seat grid for any show. Seat selections are parsed from comma-separated inputs and validated against theater bounds and active reservations.
- **FR5: Atomic Ticket Booking**: Supports reserving multiple seats in a single atomic transaction. Total price is calculated with 2-decimal financial precision. Confirmed bookings generate a unique alphanumeric booking identifier (e.g., `CB-1732501234567`).
- **FR6: Booking History & Verification**: Customers can view their personal booking history (both Confirmed and Cancelled tickets) with full seat allocation details.
- **FR7: Ticket Cancellation & Automated Refund**: Customers can cancel confirmed bookings prior to showtime. The system calculates a 100% refund, releases active seat holds, and moves seats into an archival audit table.
- **FR8: Relational Safeguards**: The system prevents the deletion of movies or shows that have existing confirmed customer reservations.
- **FR9: Administrative Analytics & Reporting**: Administrators can access real-time executive KPIs (Gross Revenue, Total Refunds, Net Revenue, Occupancy Rate), movie-wise revenue breakdowns, show-wise occupancy percentages, and date-range sales reports.

### 4.2 Non-Functional Requirements (NFR)
- **NFR1: Performance & Concurrency**: The application handles concurrent booking requests with sub-millisecond lock resolution and zero double-booking anomalies.
- **NFR2: Data Integrity & Consistency**: All multi-statement write operations are ACID-compliant. Database constraints enforce email uniqueness, positive prices, valid durations, and unique screen-seat pairs.
- **NFR3: Security**: Passwords are cryptographically hashed before storage. Role-Based Access Control (RBAC) strictly prevents customers from accessing administrative menus.
- **NFR4: Usability & Presentation**: Terminal output is formatted using structured ASCII tables, clear section banners, and intuitive prompts.
- **NFR5: Maintainability & Extensibility**: Zero hardcoded credentials in source code. All configuration is loaded dynamically via `db.properties`.

---

## 5. SYSTEM ARCHITECTURE & MODULAR DESIGN

CineBook implements a **Four-Layer Architecture**. Each layer has distinct responsibilities and strictly communicates only with its directly adjacent layer.

```mermaid
flowchart TD
    subgraph Layer1["1. Presentation Layer (main, util)"]
        UI["Main.java (Console Menus & Workflow Controller)"]
        CH["ConsoleHelper.java (Table Formatter & Scanner)"]
        IV["InputValidator.java (Regex & Date/Time Parsers)"]
    end

    subgraph Layer2["2. Service Layer (service)"]
        CS["CustomerService (Auth & RBAC)"]
        MS["MovieService (Catalog & Sorting)"]
        SS["ShowService (Scheduling & Overlap Detection)"]
        BS["BookingService (Booking Orchestration & Refunds)"]
        STS["SeatService (2D Matrix & Seat Validation)"]
        RS["ReportService (Aggregations & Analytics)"]
    end

    subgraph Layer3["3. Data Access Object Layer (database)"]
        DBC["DBConnection (Connection Factory via db.properties)"]
        CDAO["CustomerDAO"]
        MDAO["MovieDAO"]
        SDAO["ShowDAO"]
        BDAO["BookingDAO (Transactions & Row Locks)"]
        RDAO["ReportDAO (GROUP BY Analytical Queries)"]
    end

    subgraph Layer4["4. Database Layer (MySQL 8.0 Engine)"]
        T1[("users")]
        T2[("movies")]
        T3[("shows")]
        T4[("bookings")]
        T5[("booking_seats")]
        T6[("cancelled_booking_seats")]
    end

    UI --> CS & MS & SS & BS & STS & RS
    CH -.-> UI
    IV -.-> UI

    CS --> CDAO
    MS --> MDAO & BDAO
    SS --> SDAO & BDAO
    BS --> BDAO & SDAO
    RS --> RDAO

    CDAO & MDAO & SDAO & BDAO & RDAO --> DBC
    DBC --> T1 & T2 & T3 & T4 & T5 & T6
```

### 5.1 Layer Responsibilities & Isolation Invariants
1. **Presentation Layer (`main`, `util`)**:
   - Manages console user loops, menus, user prompts, and terminal tables.
   - *Architectural Invariant*: Contains zero SQL queries, zero JDBC imports, and zero business rule calculations.
2. **Service Layer (`service`)**:
   - Implements pure business logic, input validation orchestration, sorting algorithms, schedule conflict detection, and financial math.
   - *Architectural Invariant*: Contains zero `Scanner` or console I/O statements (`System.out.println`), and zero direct JDBC statements. Communicates with DAOs exclusively.
3. **Data Access Object (DAO) Layer (`database`)**:
   - Executes pure JDBC CRUD operations, prepared statements, transaction boundaries (`commit()`, `rollback()`), and result set mappings into domain models.
   - *Architectural Invariant*: Contains zero console printing. Reusable and headless; errors are bubbled up as `SQLException` or clean runtime exceptions.
4. **Database Layer (`cinebook_db`)**:
   - MySQL 8.0 InnoDB storage engine enforcing relational constraints, foreign keys, unique indices, and row-level locks.

---

## 6. OBJECT-ORIENTED PROGRAMMING IMPLEMENTATION

CineBook serves as a comprehensive demonstration of the Core Java OOP concepts required by university curriculum standards:

| OOP Concept | Project Manifestation & Concrete Implementation |
|---|---|
| **Encapsulation** | All fields across all models (`Movie`, `Show`, `Booking`, `User`) are `private`. Access is granted exclusively through validated getters and setters with boundary checks (e.g., throwing `IllegalArgumentException` for negative prices). |
| **Constructor Overloading** | `Customer` provides three distinct constructors: Default constructor, registration constructor (name, email), and full entity constructor (id, name, email, passwordHash, createdAt). |
| **Keyword `this` & `super`** | `this` is used for field disambiguation and constructor chaining (`this(...)`). `super(...)` is explicitly invoked in `Customer` and `Admin` constructors to initialize base `User` fields. |
| **Inheritance** | `User` is an `abstract` base class containing common account attributes (`userId`, `name`, `email`, `passwordHash`, `role`). `Customer` and `Admin` extend `User`, adding role-specific fields (e.g., `department` in `Admin`). |
| **Method Overriding & Polymorphism** | Base method `getRoleDisplayName()` in `User` is `abstract`. `Customer` overrides it to return `"CineBook Customer"`, while `Admin` overrides it to return `"System Administrator"`. Calls to `user.getRoleDisplayName()` resolve dynamically at runtime. |
| **Interface Polymorphism** | The `Displayable` interface defines `getDisplayDetails()`. It is implemented by `Customer`, `Admin`, `Movie`, `Show`, and `Booking`, allowing polymorphic printing of heterogeneous entities. |
| **Comparable Interface** | `Movie` implements `Comparable<Movie>`, providing natural alphabetical ordering based on movie title via `compareTo()`. |
| **Comparator Interface** | `MovieComparators` defines modular sorting strategies (`BY_RATING`, `BY_PRICE`, `BY_DURATION`) passed to `Collections.sort()` or Stream `.sorted()`. |
| **Java Collections Framework** | `ArrayList` (dynamic lists), `Set` / `HashSet` (O(1) booked seat lookups), `Map` / `HashMap` (in-memory caching), and 2D arrays (`String[][]` for seat layout). |
| **Java Stream API & Lambdas** | Used extensively in `MovieService` and `ShowService` for declarative filtering, searching, case-insensitive keyword matching, and mapping. |

---

## 7. DATABASE DESIGN & RELATIONAL SCHEMA

The database `cinebook_db` is designed in Third Normal Form (3NF) to eliminate data redundancy while maintaining relational integrity.

### 7.1 Entity-Relationship (ER) Diagram

```mermaid
erDiagram
    users ||--o{ bookings : "places"
    movies ||--o{ shows : "has"
    shows ||--o{ bookings : "booked_for"
    bookings ||--o{ booking_seats : "allocates"
    shows ||--o{ booking_seats : "reserves"
    bookings ||--o{ cancelled_booking_seats : "archives"
    shows ||--o{ cancelled_booking_seats : "tracks"

    users {
        int user_id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role
        timestamp created_at
    }

    movies {
        int movie_id PK
        varchar title
        varchar genre
        int duration
        varchar language
        decimal rating
        decimal ticket_price
    }

    shows {
        int show_id PK
        int movie_id FK
        date show_date
        time show_time
        int screen_number
        int total_seats
        decimal ticket_price
    }

    bookings {
        varchar booking_id PK
        int user_id FK
        int show_id FK
        decimal total_amount
        timestamp booking_date
        varchar status
        timestamp cancellation_date
        decimal refund_amount
    }

    booking_seats {
        int booking_seat_id PK
        varchar booking_id FK
        int show_id FK
        varchar seat_number
    }

    cancelled_booking_seats {
        int id PK
        varchar booking_id FK
        int show_id FK
        varchar seat_number
        timestamp cancelled_at
    }
```

### 7.2 Database Table Specifications

#### 1. Table: `users`
Stores user accounts for both customers and administrators.
- `user_id` INT AUTO_INCREMENT PRIMARY KEY
- `name` VARCHAR(100) NOT NULL
- `email` VARCHAR(150) NOT NULL UNIQUE
- `password_hash` VARCHAR(255) NOT NULL (SHA-256 digest)
- `role` VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER' (CHECK: role IN ('CUSTOMER', 'ADMIN'))
- `created_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP

#### 2. Table: `movies`
Stores the movie catalog.
- `movie_id` INT AUTO_INCREMENT PRIMARY KEY
- `title` VARCHAR(150) NOT NULL (INDEX: `idx_movies_title`)
- `genre` VARCHAR(80) NOT NULL
- `duration` INT NOT NULL (CHECK: duration > 0)
- `language` VARCHAR(50) NOT NULL
- `rating` DECIMAL(3, 1) NOT NULL (CHECK: rating BETWEEN 0.0 AND 10.0)
- `ticket_price` DECIMAL(10, 2) NOT NULL (CHECK: ticket_price > 0.00)

#### 3. Table: `shows`
Stores screening sessions for movies across screens.
- `show_id` INT AUTO_INCREMENT PRIMARY KEY
- `movie_id` INT NOT NULL (FK -> `movies(movie_id)` ON DELETE CASCADE)
- `show_date` DATE NOT NULL
- `show_time` TIME NOT NULL
- `screen_number` INT NOT NULL (CHECK: screen_number > 0)
- `total_seats` INT NOT NULL DEFAULT 20 (CHECK: total_seats > 0)
- `ticket_price` DECIMAL(10, 2) NOT NULL DEFAULT 0.00
- INDEX: `idx_shows_schedule (show_date, show_time)`

#### 4. Table: `bookings`
Stores master booking records.
- `booking_id` VARCHAR(20) PRIMARY KEY
- `user_id` INT NOT NULL (FK -> `users(user_id)` ON DELETE CASCADE)
- `show_id` INT NOT NULL (FK -> `shows(show_id)` ON DELETE CASCADE)
- `total_amount` DECIMAL(10, 2) NOT NULL (CHECK: total_amount >= 0.00)
- `booking_date` TIMESTAMP DEFAULT CURRENT_TIMESTAMP
- `status` VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' (CHECK: status IN ('CONFIRMED', 'CANCELLED'))
- `cancellation_date` TIMESTAMP NULL DEFAULT NULL
- `refund_amount` DECIMAL(10, 2) NOT NULL DEFAULT 0.00

#### 5. Table: `booking_seats`
Stores active seat allocations.
- `booking_seat_id` INT AUTO_INCREMENT PRIMARY KEY
- `booking_id` VARCHAR(20) NOT NULL (FK -> `bookings(booking_id)` ON DELETE CASCADE)
- `show_id` INT NOT NULL (FK -> `shows(show_id)` ON DELETE CASCADE)
- `seat_number` VARCHAR(10) NOT NULL
- **UNIQUE KEY `uk_show_seat` (`show_id`, `seat_number`)**: Enforces database-level uniqueness; prevents double-booking of any seat on a given show.

#### 6. Table: `cancelled_booking_seats`
Archival table preserving historical seat reservations for cancelled bookings.
- `id` INT AUTO_INCREMENT PRIMARY KEY
- `booking_id` VARCHAR(20) NOT NULL (FK -> `bookings(booking_id)` ON DELETE CASCADE)
- `show_id` INT NOT NULL (FK -> `shows(show_id)` ON DELETE CASCADE)
- `seat_number` VARCHAR(10) NOT NULL
- `cancelled_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP

---

## 8. CORE ALGORITHMS & BUSINESS LOGIC

### 8.1 2D Seat Matrix Generation Algorithm
Auditorium seating is generated dynamically based on total capacity:
1. Standard row length is configured as $C = 5$ seats per row.
2. The number of rows is calculated as $R = \lceil \text{totalSeats} / C \rceil$.
3. Row letters are derived using ASCII character offsets: $\text{Row Letter} = (\text{char})('A' + r)$.
4. Each seat code is formulated as `String.format("%c%d", rowChar, col)`.
5. When building the terminal display, a `HashSet<String>` containing booked seats is queried in $O(1)$ time:
   - If `bookedSeats.contains(seatCode)`: Print `"[ X ]"` (Occupied).
   - Else: Print `"[ ]"` (Available).

### 8.2 Show Scheduling Conflict Detection Algorithm
To prevent scheduling two movies simultaneously in the same auditorium:
1. Given a new show $S_{\text{new}}$ with date $D$, start time $T_{\text{start}}$, screen $K$, and movie duration $M_{\text{dur}}$:
2. Derive end time: $T_{\text{end}} = T_{\text{start}} + M_{\text{dur}} + 15\text{ mins (cleaning buffer)}$.
3. Query all existing shows on screen $K$ on date $D$.
4. Check for temporal overlap:
   $$\text{Conflict} \iff (T_{\text{start}} < E_{\text{existing}}) \land (T_{\text{end}} > S_{\text{existing}})$$
5. If any conflict exists, throw `IllegalArgumentException` and reject the schedule.

### 8.3 Atomic Booking Transaction Flowchart

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant BookingService
    participant BookingDAO
    participant MySQL

    Customer->>BookingService: bookTickets(userId, showId, ["A1", "A2"])
    BookingService->>BookingDAO: createBookingTransactional(booking, seats)
    Note over BookingDAO,MySQL: conn.setAutoCommit(false)
    BookingDAO->>MySQL: SELECT seat_number FROM booking_seats WHERE show_id=? FOR UPDATE
    MySQL-->>BookingDAO: Return locked reserved seats
    alt Seat Collision Detected
        BookingDAO-->>BookingService: Throw Collision Exception
        BookingDAO->>MySQL: conn.rollback()
        BookingService-->>Customer: Display Error: Seat Already Booked
    else All Seats Available
        BookingDAO->>MySQL: INSERT INTO bookings (...) VALUES (...)
        loop For each seat
            BookingDAO->>MySQL: INSERT INTO booking_seats (...) VALUES (...)
        end
        BookingDAO->>MySQL: conn.commit()
        Note over BookingDAO,MySQL: conn.setAutoCommit(true)
        BookingDAO-->>BookingService: Return Confirmed Booking
        BookingService-->>Customer: Display Booking Confirmation Receipt
    end
```

### 8.4 Ticket Cancellation & Seat Release Algorithm
When a customer requests a cancellation:
1. Retrieve booking record. Validate that `userId` matches the session customer (or administrator).
2. Validate that `status == 'CONFIRMED'`. If already cancelled, throw `IllegalStateException`.
3. Check showtime: If $\text{showDateTime} \le \text{LocalDateTime.now()}$, reject cancellation (no past refunds).
4. Initiate database transaction (`setAutoCommit(false)`):
   - Update `bookings` header: `status = 'CANCELLED'`, `cancellation_date = NOW()`, `refund_amount = total_amount`.
   - Copy seats from `booking_seats` into `cancelled_booking_seats`.
   - Delete seats from `booking_seats` (instantly freeing them for other customers).
   - Commit transaction.
5. Historical queries execute `UNION ALL` across `booking_seats` and `cancelled_booking_seats` so past receipts remain 100% accurate.

---

## 9. TRANSACTION MANAGEMENT & CONCURRENCY CONTROL

### 9.1 ACID Properties in CineBook
- **Atomicity**: Either the booking header and all seat records are committed together, or nothing is written. Tested in `Phase5Test` and `Phase6Test` via simulated SQL failure.
- **Consistency**: Relational constraints (FKs, CHECKs, UKs) are strictly preserved. Net revenue calculations mathematically equal Gross Revenue minus Total Refunds.
- **Isolation**: Read Committed / Repeatable Read isolation levels ensure concurrent sessions cannot read uncommitted seat holds.
- **Durability**: Upon `conn.commit()`, data is permanently persisted to MySQL InnoDB redo logs.

### 9.2 Concurrency Verification: The CountDownLatch Experiment
To prove that CineBook is race-condition proof, `Phase7Test` implements a multi-threaded stress test:
- **Setup**: Two independent threads ($T_1$ and $T_2$) represent two different customers (Alice and Bob) attempting to book the exact same seat (`C1`) for the same show.
- **Synchronization**: A `CountDownLatch(1)` holds both threads until released simultaneously, firing their JDBC transactions at the identical millisecond.
- **Result**:
  - Exactly one thread succeeds ($N_{\text{success}} = 1$) and commits the booking.
  - The second thread is immediately rejected ($N_{\text{failure}} = 1$) due to the composite unique key constraint `uk_show_seat` throwing MySQL Error 1062 (Duplicate Key).
  - Database verification confirms that exactly one row exists in `booking_seats` for seat `C1`.

---

## 10. VERIFICATION, TESTING & QUALITY ASSURANCE

CineBook was verified using an incremental, multi-phase testing strategy. All 6 test suites execute cleanly with zero external test runners, utilizing standard Java assertions:

### 10.1 Master Test Suite Summary Table

| Test Suite | Class Name | Total Scenarios | Passed | Failed | Success Rate |
|---|---|:---:|:---:|:---:|:---:|
| **Phase 2** | `test.ModelTest` | 10 | 10 | 0 | 100% |
| **Phase 3** | `test.DatabaseTest` | 11 | 11 | 0 | 100% |
| **Phase 4** | `test.Phase4Test` | 27 | 27 | 0 | 100% |
| **Phase 5** | `test.Phase5Test` | 30 | 30 | 0 | 100% |
| **Phase 6** | `test.Phase6Test` | 33 | 33 | 0 | 100% |
| **Phase 7** | `test.Phase7Test` | 35 | 35 | 0 | 100% |
| **CUMULATIVE** | **All Suites** | **146** | **146** | **0** | **100%** |

### 10.2 Phase 7 Master Test Coverage (35 Scenarios)
1. **Part 1: End-to-End 20-Step Lifecycle Workflow (Tests 1–20)**:
   - Full customer journey from account registration, login, movie browsing, genre filtering, show scheduling, seat matrix inspection, multi-seat reservation, receipt generation, booking history inspection, admin login, global analytics review, customer cancellation, 100% refund verification, seat release verification, re-booking of released seats by Bob, and audit consistency.
2. **Part 2: Negative Scenarios & Defensive Bounds (Tests 21–30)**:
   - Rejection of invalid credentials, duplicate email registration, already-booked seats, out-of-range seats (`F1` in 25-seat hall), unauthorized cancellation attempts, past-show cancellation rejection, double-cancellation idempotency, auditorium schedule overlap prevention, and RBAC admin portal protection.
3. **Part 3: Multi-Threaded Concurrency & Race Conditions (Tests 31–33)**:
   - Simultaneous booking race condition on seat `C1` via `CountDownLatch`.
   - MySQL unique index `uk_show_seat` invariant check.
   - Concurrent cancellation race condition idempotency check.
4. **Part 4: Relational Safeguards & Cascade Protection (Tests 34–35)**:
   - Verification that `MovieService.deleteMovie` blocks deletion when bookings exist.
   - Verification that `ShowService.deleteShow` blocks deletion when bookings exist.

---

## 11. CRITICAL SECURITY & ENGINEERING AUDIT

### 11.1 Layer Separation & Code Cleanliness Audit
- **Zero SQL in Presentation / Service**: Verified via static audit. All SQL statements (`SELECT`, `INSERT`, `UPDATE`, `DELETE`) are isolated inside `database/*DAO.java`.
- **Zero Console I/O in DAO**: Verified. DAOs communicate errors strictly via thrown exceptions and return typed domain objects or collections.
- **SQL Injection Prevention**: 100% of dynamic queries use parameterized `PreparedStatement`. Zero dynamic SQL string concatenation exists in the codebase.
- **Resource Leak Prevention**: All JDBC `Connection`, `PreparedStatement`, and `ResultSet` objects are wrapped in `try-with-resources` blocks to prevent socket exhaustion.

### 11.2 Password Security Analysis
- **Current State**: CineBook stores passwords as SHA-256 cryptographic digests in hexadecimal format.
- **Limitations**: Plain SHA-256 is an un-salted, ultra-fast cryptographic hash designed for data integrity rather than credential storage. If a database dump is compromised, it is susceptible to pre-computed rainbow table lookups and brute-force GPU cracking.
- **Engineering Justification & Trade-off**: In accordance with the academic scope and backward compatibility with existing project phases, SHA-256 was retained.
- **Production Roadmap**: In a commercial production environment, passwords should be stored using a salted, slow key derivation function such as PBKDF2 with HMAC-SHA512, bcrypt (work factor 12+), or Argon2id.

### 11.3 Relational Deletion & Foreign Key Cascades
- **Database Configuration**: Table definitions declare `ON DELETE CASCADE` on foreign keys.
- **Application-Level Defense**: `MovieService` and `ShowService` explicitly query `BookingDAO.hasBookingsForMovie()` and `hasBookingsForShow()`. If active or historical bookings exist, deletion is blocked and a user-facing warning is displayed.
- **Production Recommendation**: Schema foreign keys should be updated to `ON DELETE RESTRICT` or soft-deletes (`is_deleted` flag) to guarantee that financial audit trails cannot be accidentally deleted by direct database administrators.

---

## 12. KNOWN LIMITATIONS & FUTURE SCOPE

| Area | Current Implementation | Limitation | Recommended Future Enhancement |
|---|---|---|---|
| **User Interface** | Standard Console Terminal (System.in / System.out) | Text-based only; no graphical seat map or mobile layout | Web frontend with React or mobile application in Flutter |
| **Payment Gateway** | Console-simulated payment flow with mock confirmation | No actual card processing or banking settlement | Integration with Razorpay, Stripe, or UPI payment gateways |
| **Session Management** | In-memory `currentUser` reference in `Main.java` | Session is tied to console execution life-cycle | Distributed session store using Redis or JWT bearer tokens |
| **Auditorium Layouts** | Uniform rectangular grid ($R \times C$) | No specialized tiers (VIP, Recliner, Balcony) | Dynamic JSON theater seating layouts with tiered pricing |
| **Notification Engine** | Console receipts and ticket summaries | No real-time email or SMS communication | Asynchronous email/SMS integration via JavaMail / Twilio |

---

## 13. CONCLUSION & ACADEMIC REFLECTION

The **CineBook** project successfully achieves all design goals, functional specifications, and academic objectives established for the 3rd-semester B.Tech CSE Java course.

Through pure Core Java and raw JDBC, the project demonstrates mastery of fundamental software engineering principles:
1. Object-Oriented Modeling with clean encapsulation and polymorphic behavior.
2. Robust relational database architecture with strict data normalization.
3. ACID-compliant transaction boundaries with multi-statement rollback safety.
4. Concurrency protection against race conditions using composite unique constraints.
5. Professional software testing methodology verified by a 146-test automated regression suite.

CineBook provides a solid foundation for enterprise software engineering, serving as a clean, modular, and demonstrable capstone project for university evaluation.

---
*End of Report.*
