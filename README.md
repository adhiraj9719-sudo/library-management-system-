# Library Management System

A Java library system with **two front ends on one data layer**: a Swing desktop application for
librarians and members, and a **servlet-based web portal** (embedded Tomcat) that members can open in
any browser. Both use the same JDBC data-access classes and the same business rules, backed by MySQL.

```mermaid
flowchart LR
    subgraph Desktop["Swing desktop app"]
        UI["LoginFrame, Librarian and Member dashboards"]
    end
    subgraph Web["Servlet web portal (embedded Tomcat)"]
        F["Filters: SecurityHeaders, Auth"] --> S["13 HttpServlets"]
    end
    UI --> SVC
    S --> SVC
    SVC["Services: AuthService, LibraryService, DueDateNotifier"] --> DAO["DAO interfaces"]
    DAO --> JDBC["JDBC implementations"] --> DB[("MySQL 8")]
```

## Features

| Librarian | Member |
|---|---|
| Add, edit, delete books | Search the catalogue by title, author or genre |
| Create and delete members | Borrow and return books (14-day loans, max 5 at once) |
| Issue and return books, see every loan | See loan history and due dates |
| Inventory report with bar chart, CSV export | Alerts for due and overdue books |
| Start the web portal from the GUI | Change password and profile |

## Quick start (no database needed)

Requires **JDK 17+** and **Maven 3.9+**.

```bash
mvn package
java -jar target/library-management-system-2.0.0.jar --demo
```

`--demo` uses a temporary in-memory database with sample books. Sign in with
`admin@library.local` / `Stacks-Desk-2026-Demo` (librarian) or `member@library.local` / `Stacks-Reader-2026`.
These passwords are public: demo mode is for trying the app only. Open the **Web portal** tab and
press *Start web portal* to try the servlets at http://localhost:8080.

## Running with MySQL

1. Install MySQL 8 and make sure it is running. The tables are created automatically on first start
   (the same script is in [`db/schema.sql`](db/schema.sql) if you prefer to run it yourself).
2. `cp db.properties.example db.properties` and put your MySQL user and password in it.
   `db.properties` is git-ignored, so credentials are never committed.
3. `java -jar target/library-management-system-2.0.0.jar`

**First librarian.** No password is built in. On the first start a random one is generated and printed
once in the console; sign in and change it on the **Account** tab. To choose it yourself set
`admin.password` (or `LIBRARY_ADMIN_PASSWORD`); it must satisfy the password policy.

Other modes: `--web` starts only the web portal with no window (for a server or a quick demo), and
`-Dlibrary.config=/path/to/file.properties` uses another config file. Every setting can be overridden
with an environment variable, see [`db.properties.example`](db.properties.example).

## Servlet implementation

The web portal is written directly against the Jakarta Servlet 6 API and runs on an embedded Tomcat
10.1. **No web framework is used**: everything below is plain servlet code.

`WebAppInitializer` (a `ServletContainerInitializer`, the Java equivalent of `web.xml`) registers it all
when the container starts.

| URL | Servlet | What it shows |
|---|---|---|
| `/` | `HomeServlet` | Redirects by role (librarian, member or anonymous) |
| `/login` | `LoginServlet` | GET form, POST sign-in; new session id after login |
| `/logout` | `LogoutServlet` | POST only, invalidates the session |
| `/register` | `RegisterServlet` | Self-registration with the password policy |
| `/catalog` | `CatalogServlet` | Public search with paging; Borrow buttons for members |
| `/api/books` | `BookApiServlet` | JSON API (`?q=...&field=title`) |
| `/member` | `MemberServlet` | My loans and alerts |
| `/member/borrow`, `/member/return`, `/member/alerts-read` | `MemberActionServlet` | One servlet on three URLs, told apart by `getServletPath()` |
| `/account/password` | `PasswordServlet` | Change password (any role) |
| `/librarian` | `LibrarianServlet` | Dashboard (GET) and "run due-date check" (POST) |
| `/librarian/report.csv` | `ReportCsvServlet` | CSV download with `Content-Disposition` |
| `/health` | `HealthServlet` | JSON liveness probe |
| `/error` | `ErrorServlet` | Shared error page, reached by `RequestDispatcher.forward` |

**Filters** run before the servlets: `SecurityHeadersFilter` (CSP, X-Frame-Options, nosniff, no-store,
UTF-8 request decoding) on every request, and `AuthFilter` on `/member/*`, `/librarian/*` and `/account/*`
(anonymous visitors go to `/login`, the wrong role gets 403). **Listener:** `SessionAuditListener`
(`HttpSessionListener`) counts live sessions for `/health`.

Servlet API features used: `HttpServlet` `doGet`/`doPost`, `service` override, `HttpServletRequest` and
`HttpServletResponse`, `HttpSession` (`changeSessionId`, `invalidate`, attributes), `ServletContext`
attributes, `SessionCookieConfig` (HttpOnly, SameSite, Secure, timeout), `Filter`, `RequestDispatcher.forward`,
Post-Redirect-Get with one-time flash messages, content types, status codes and downloads.

## What this version improves

### Password security
- **PBKDF2-HMAC-SHA256** (600,000 iterations, random 16-byte salt per password) instead of Review 1's plain
  SHA-256. Compared in constant time. The iteration count is stored with each hash so it can be raised later.
- **Automatic migration:** old SHA-256 hashes still work and are replaced with a PBKDF2 hash the first time
  that user signs in, so nobody is locked out and the table upgrades itself.
- **Password policy:** at least 10 characters; at most 72 bytes; no common passwords or easy variations
  (`Welcome2026`, `P@ssw0rd!`); no repeats or sequences; nothing built from the user's name or email.
  It favours length over "one capital and one symbol" rules (NIST SP 800-63B), so a passphrase is both
  strong and allowed. Enforced for registration, librarian-created members and every password change.
- **Lockout:** 5 failed sign-ins lock an email address for 15 minutes. The lock is checked before the
  password, applies to unknown emails too, and unknown emails take as long to reject as real ones, so
  attackers learn nothing about which accounts exist. (Trade-off: someone can lock another person's email
  out for the lock period.)
- **No default credentials.** First librarian password is generated; demo passwords exist only in `--demo`.
- Web: CSRF token on every POST form, new session id at sign-in, HttpOnly and SameSite cookies, output
  escaped, CSV formula injection neutralised.

### Automated testing
JUnit 5 with three layers:

| Layer | Classes | Needs |
|---|---|---|
| Unit | `PasswordPolicyTest`, `PasswordHasherTest`, `LoginAttemptTrackerTest`, `CsvAndJsonTest`, `HtmlTest`, `AppConfigTest`, `UiComponentsTest` | nothing |
| Service (in-memory fake DAOs) | `AuthServiceTest`, `LibraryServiceTest`, `DueDateNotifierTest` | nothing |
| Integration | `JdbcIntegrationTest` (real SQL, transactions, constraints, an 8-thread race for the last copy), `WebIntegrationTest` (real HTTP against embedded Tomcat) | in-memory H2 + Tomcat, started by the tests |

```bash
mvn test      # run the tests
mvn verify    # tests + JaCoCo report (target/site/jacoco/index.html) + 60% line-coverage floor
```

CI (GitHub Actions) runs `mvn verify` on Java 17 and 21 for every push and pull request. The coverage
floor excludes the Swing windows, which need a screen.

### GUI responsiveness
- **Nothing slow runs on the Event Dispatch Thread.** Every database call, password hash and server start
  goes through `Async` (a `SwingWorker` wrapper): controls are disabled and the cursor shows busy while it
  runs, and results come back on the EDT. The window never freezes.
- **Debounced search:** the catalogue searches as you type, but only after you pause (300 ms), and table
  filters wait 250 ms, so typing is never a query per keystroke.
- **Layouts resize:** `GridBagLayout`/`BorderLayout` throughout, minimum window sizes, a bar chart that
  scales to the window, row heights that follow the font (high-DPI screens), click-to-sort tables.
- **Honest loading states** ("Loading...", row counts, error dialogs) and background alert polling that
  only runs while the window is visible.
- The web portal is responsive too: mobile viewport, fluid type, scrollable tables, stacked forms.

## Project layout

```
src/main/java/com/library/
  App.java, AppContext.java, Seeder.java    entry point, wiring, first-run data
  config/    AppConfig                      settings (file + environment)
  model/     Person > Librarian, Member; Book, LoanRecord, Notification
  exception/ LibraryException and subclasses
  security/  PasswordHasher, PasswordPolicy, PasswordGenerator, LoginAttemptTracker
  dao/       GenericDAO<T>, Searchable<T>, BookDAO, UserDAO, LoanDAO, NotificationDAO
  dao/jdbc/  Database (generic JDBC helper), Jdbc*DAO, SchemaLoader
  service/   AuthService, LibraryService, DueDateNotifier (background thread)
  web/       servlets, filters, listener, WebAppInitializer, WebServer
  ui/        Swing windows and panels, Async, TablePanel<T>, BarChartPanel
  util/      Csv, Json
db/schema.sql
```

Design notes: `Person` is abstract and `getRole()` is overridden (polymorphism); `GenericDAO<T>` and
`Searchable<T>` are interfaces implemented by the DAOs; `Database.query` is a generic helper over
`RowMapper<T>`; every query is a `PreparedStatement` and the search column comes from a whitelist;
borrowing runs in one JDBC transaction with `SELECT ... FOR UPDATE` and a `synchronized` lock in the service.

## Limitations

- Lockout state is in memory (it resets when the app restarts) and is per email address.
- The web portal serves plain HTTP on localhost by default. For real deployment put it behind a TLS
  reverse proxy and set `web.cookie-secure=true`.
- Members registered through Review 1 keep working, but librarians must be created by the first-run
  seeding or directly in the database; there is no "create librarian" screen.

## License

MIT, see [LICENSE](LICENSE).
