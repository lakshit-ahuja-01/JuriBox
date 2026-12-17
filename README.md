# Court Case Scheduling Simulator (JuriBox)

A console-based Java application simulating automated court case scheduling, judge and courtroom allocation, multi-constraint conflict checking, rescheduling, concurrent session execution, and persistence across MySQL JDBC and local CSV/text streams.

---

## Project Overview

In busy judiciary systems, manual case scheduling frequently causes:
- Double-booking judges or courtrooms across overlapping time slots.
- Scheduling hearing sessions when a judge or courtroom is unavailable or on non-working Sundays.
- Assigning cases to judges outside their domain of expertise/specialization.
- Housing high-risk criminal undertrials in standard, unreinforced courtrooms.
- Neglecting urgent constitutional or high-stake matters in the docket backlog.

**JuriBox** solves these challenges using strategy-driven greedy scheduling (`UrgencyFirstStrategy` and `ShortestDurationStrategy`), multi-constraint conflict validation, full CRUD management, and live multithreaded courtroom simulation.

---

## Project Structure

```text
JuriBox/
├── run.bat                              # Windows compile & launch script (supports --test)
├── run.sh                               # macOS / Linux compile & launch script (supports --test)
├── bin/                                 # Compiled Java bytecode
├── lib/                                 # MySQL Connector/J driver (mysql-connector-j.jar)
├── data/                                # Runtime exports & MySQL config (gitignored)
│   ├── db.properties                    # Auto-generated JDBC connection properties
│   ├── schedule_export.txt              # Exported court schedule summary
│   └── *.csv                            # judges.csv, courtrooms.csv, cases.csv, schedules.csv
└── src/
    └── juribox/
        ├── app/
        │   └── Main.java                # Interactive 13-option console UI & dispatcher
        ├── exception/
        │   └── CourtSchedulingException.java
        ├── model/
        │   ├── Case.java                # Abstract Comparable domain model + enums
        │   ├── CivilCase.java           # Civil domain subtype
        │   ├── CriminalCase.java        # Criminal & high-security subtype
        │   ├── PropertyCase.java        # Property & injunction subtype
        │   ├── SchedulableResource.java # Abstract base for slot availability & booking
        │   ├── Judge.java               # Judge model, specialization & slot tracking
        │   ├── Courtroom.java           # Courtroom model, security level & slot tracking
        │   ├── Schedule.java            # Comparable booking record
        │   └── PageResult.java          # Generic paginated search response
        ├── service/
        │   ├── SchedulingStrategy.java  # Urgency-First & Throughput-First strategies
        │   ├── Scheduler.java           # PriorityQueue greedy slot allocator
        │   ├── ConflictChecker.java     # Overlap, hours, specialization & security checks
        │   ├── CourtSimulation.java     # Multithreaded sessions, Clerk producer & interrupt
        │   ├── DatabaseManager.java     # MySQL JDBC persistence & db.properties loader
        │   └── CourtManager.java        # Central facade, CRUD, streams, CSV, & analytics
        └── test/
            └── SimulatorTest.java       # Automated end-to-end integration test suite
```

---

## Key Features (13-Option Console Menu)

1. **Case & Resource Registration:** Register, update, complete, cancel, or delete cases, and register/view judges and courtrooms.
2. **Automated Strategy Scheduling:** Schedule pending cases via `UrgencyFirstStrategy` or `ShortestDurationStrategy` across dynamically generated non-Sunday court dates.
3. **Rescheduling & Conflict Detection:** Reassign hearing dates, slots, judges, or courtrooms while enforcing specialization, high-security, daily capacity, and double-booking rules.
4. **2D Timetable Grid & Utilization Analytics:** Render per-courtroom slot matrices and judge/room utilization metrics.
5. **Stream Search & Pagination:** Filter cases by keyword, type, priority, or status with `PageResult<Case>` navigation.
6. **Live Multithreaded Simulation:** Run concurrent courtroom threads (`wait()` / `notifyAll()`) with early adjournment via `ENTER`.
7. **Persistence & Bulk Import:** Sync to MySQL via JDBC, export/import CSV files (`FileReader`/`FileWriter`), export text schedules (`FileOutputStream`), and bulk-load case scripts via `StreamTokenizer`.

---

## How to Compile and Run

### Prerequisites
- Java Development Kit (JDK 21 or higher)
- *(Optional)* MySQL Server for JDBC persistence (application runs offline with local CSV/file persistence if MySQL is unavailable)

### Quick Start (Recommended)
From the project root directory:
```bash
# Windows: compile and launch interactive app
run.bat

# Windows: compile and run automated test suite
run.bat --test

# macOS / Linux: compile and launch interactive app
./run.sh

# macOS / Linux: compile and run automated test suite
./run.sh --test
```

### Manual Compilation & Execution
```bash
# Compile all source files into bin directory
javac -encoding UTF-8 -cp "lib/*" -d bin src/juribox/exception/*.java src/juribox/model/*.java src/juribox/service/*.java src/juribox/app/*.java src/juribox/test/*.java

# Windows
java -cp "bin;lib/*" juribox.app.Main
java -cp "bin;lib/*" -ea juribox.test.SimulatorTest

# macOS / Linux
java -cp "bin:lib/*" juribox.app.Main
java -cp "bin:lib/*" -ea juribox.test.SimulatorTest
```

### MySQL Configuration (Optional)
On first run, JuriBox creates `data/db.properties` (`db.url`, `db.user`, `db.password`). You can edit that file or override settings using environment variables:
- `JURIBOX_DB_URL`
- `JURIBOX_DB_USER`
- `JURIBOX_DB_PASSWORD`
