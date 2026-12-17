package juribox.service;

import juribox.model.*;
import juribox.model.Case.*;

import java.io.*;
import java.sql.*;
import java.util.*;

/*
  Module: Relational Persistence Engine & MySQL JDBC Connectivity
  Member: Lakshit
  Date: 20 November 2026 - 21 November 2026
  Topic: MySQL JDBC (Driver, PreparedStatement, ResultSet, Batch Transactions, db.properties)
 */
public final class DatabaseManager {
    private static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/juribox_db?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC";
    private static final String DEFAULT_DB_USER = "root";
    private static final String DEFAULT_DB_PASSWORD = "[PASSWORD]";

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private volatile boolean dbReachable;

    public DatabaseManager(String dataDirectory) {
        File dir = new File(dataDirectory);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        Properties props = loadOrCreateProperties(new File(dir, "db.properties"));
        this.dbUrl = resolveSetting("JURIBOX_DB_URL", props, "db.url", DEFAULT_DB_URL);
        this.dbUser = resolveSetting("JURIBOX_DB_USER", props, "db.user", DEFAULT_DB_USER);
        this.dbPassword = resolveSetting("JURIBOX_DB_PASSWORD", props, "db.password", DEFAULT_DB_PASSWORD);

        initializeSchema();
    }

    private Properties loadOrCreateProperties(File propFile) {
        Properties props = new Properties();
        if (propFile.exists()) {
            try (FileInputStream fis = new FileInputStream(propFile)) {
                props.load(fis);
            } catch (IOException e) {
                System.err.println("[CONFIG WARNING] Could not read " + propFile.getPath() + ": " + e.getMessage());
            }
        } else {
            props.setProperty("db.url", DEFAULT_DB_URL);
            props.setProperty("db.user", DEFAULT_DB_USER);
            props.setProperty("db.password", DEFAULT_DB_PASSWORD);
            try (FileOutputStream fos = new FileOutputStream(propFile)) {
                props.store(fos, "JuriBox MySQL Database Configuration");
            } catch (IOException ignored) {
            }
        }
        return props;
    }

    private static String resolveSetting(String envKey, Properties props, String propKey, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.trim().isEmpty()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        return (propVal != null && !propVal.trim().isEmpty()) ? propVal.trim() : fallback;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
        dbReachable = true;
        return conn;
    }

    public boolean isConnected() {
        return dbReachable;
    }

    public boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            dbReachable = false;
            return false;
        }
    }

    private void initializeSchema() {
        String createCasesSql = "CREATE TABLE IF NOT EXISTS cases (" +
                "case_id VARCHAR(50) PRIMARY KEY, " +
                "title VARCHAR(255) NOT NULL, " +
                "case_type VARCHAR(50) NOT NULL, " +
                "priority VARCHAR(50) NOT NULL, " +
                "duration_slots INT NOT NULL, " +
                "required_specialization VARCHAR(50) NOT NULL, " +
                "status VARCHAR(50) NOT NULL, " +
                "assigned_schedule_id VARCHAR(50), " +
                "jurisdiction_zone VARCHAR(50) DEFAULT 'ANY', " +
                "preferred_date VARCHAR(50), " +
                "dispute_amount DOUBLE, " +
                "mediation_attempted INT, " +
                "in_custody INT, " +
                "violent_offense INT, " +
                "property_location VARCHAR(255), " +
                "injunction_requested INT" +
                ");";

        String createJudgesSql = "CREATE TABLE IF NOT EXISTS judges (" +
                "judge_id VARCHAR(50) PRIMARY KEY, " +
                "name VARCHAR(255) NOT NULL, " +
                "specialization VARCHAR(50) NOT NULL" +
                ");";

        String createCourtroomsSql = "CREATE TABLE IF NOT EXISTS courtrooms (" +
                "courtroom_id VARCHAR(50) PRIMARY KEY, " +
                "room_name VARCHAR(255) NOT NULL, " +
                "high_security INT NOT NULL, " +
                "jurisdiction_zone VARCHAR(50) DEFAULT 'Central', " +
                "higher_bench INT DEFAULT 0" +
                ");";

        String createSchedulesSql = "CREATE TABLE IF NOT EXISTS schedules (" +
                "schedule_id VARCHAR(50) PRIMARY KEY, " +
                "case_id VARCHAR(50) NOT NULL, " +
                "judge_id VARCHAR(50) NOT NULL, " +
                "courtroom_id VARCHAR(50) NOT NULL, " +
                "hearing_date VARCHAR(50) NOT NULL, " +
                "start_slot INT NOT NULL, " +
                "duration_slots INT NOT NULL" +
                ");";

        try (Connection conn = getConnection();
                Statement stmt = conn.createStatement()) {
            stmt.execute(createCasesSql);
            stmt.execute(createJudgesSql);
            stmt.execute(createCourtroomsSql);
            stmt.execute(createSchedulesSql);
            ensureColumnExists(conn, "cases", "jurisdiction_zone", "VARCHAR(50) DEFAULT 'ANY'");
            ensureColumnExists(conn, "cases", "preferred_date", "VARCHAR(50)");
            ensureColumnExists(conn, "courtrooms", "jurisdiction_zone", "VARCHAR(50) DEFAULT 'Central'");
            ensureColumnExists(conn, "courtrooms", "higher_bench", "INT DEFAULT 0");
        } catch (SQLException e) {
            dbReachable = false;
            System.err.println("[JDBC NOTICE] MySQL connection pending (" + e.getMessage() + ")");
            System.err.println("[JDBC TIP] Update 'data/db.properties' or set JURIBOX_DB_PASSWORD to enable MySQL sync.");
        }
    }

    private void ensureColumnExists(Connection conn, String table, String column, String definition) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet cols = meta.getColumns(null, null, table, column)) {
            if (!cols.next()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition + ";");
                }
            }
        }
    }

    public void saveCase(Case c) throws SQLException {
        try (Connection conn = getConnection()) {
            saveCase(conn, c);
        }
    }

    private void saveCase(Connection conn, Case c) throws SQLException {
        String sql;
        if (c instanceof CivilCase) {
            sql = "REPLACE INTO cases (" +
                    "case_id, title, case_type, priority, duration_slots, required_specialization, " +
                    "status, assigned_schedule_id, jurisdiction_zone, preferred_date, dispute_amount, mediation_attempted" +
                    ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);";
        } else if (c instanceof CriminalCase) {
            sql = "REPLACE INTO cases (" +
                    "case_id, title, case_type, priority, duration_slots, required_specialization, " +
                    "status, assigned_schedule_id, jurisdiction_zone, preferred_date, in_custody, violent_offense" +
                    ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);";
        } else {
            sql = "REPLACE INTO cases (" +
                    "case_id, title, case_type, priority, duration_slots, required_specialization, " +
                    "status, assigned_schedule_id, jurisdiction_zone, preferred_date, property_location, injunction_requested" +
                    ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);";
        }

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getCaseId());
            ps.setString(2, c.getTitle());
            ps.setString(3, c.getCaseType().name());
            ps.setString(4, c.getPriority().name());
            ps.setInt(5, c.getDurationSlots());
            ps.setString(6, c.getRequiredSpecialization().name());
            ps.setString(7, c.getStatus().name());
            ps.setString(8, c.getAssignedScheduleId());
            ps.setString(9, c.getJurisdictionZone());
            ps.setString(10, c.getPreferredDate());

            if (c instanceof CivilCase) {
                CivilCase civil = (CivilCase) c;
                ps.setDouble(11, civil.getDisputeAmount());
                ps.setInt(12, civil.isMediationAttempted() ? 1 : 0);
            } else if (c instanceof CriminalCase) {
                CriminalCase crim = (CriminalCase) c;
                ps.setInt(11, crim.isInCustody() ? 1 : 0);
                ps.setInt(12, crim.isViolentOffense() ? 1 : 0);
            } else if (c instanceof PropertyCase) {
                PropertyCase prop = (PropertyCase) c;
                ps.setString(11, prop.getPropertyLocation());
                ps.setInt(12, prop.isInjunctionRequested() ? 1 : 0);
            }

            ps.executeUpdate();
        }
    }

    public void saveJudge(Judge judge) throws SQLException {
        try (Connection conn = getConnection()) {
            saveJudge(conn, judge);
        }
    }

    private void saveJudge(Connection conn, Judge judge) throws SQLException {
        String sql = "REPLACE INTO judges (judge_id, name, specialization) VALUES (?, ?, ?);";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, judge.getJudgeId());
            ps.setString(2, judge.getName());
            ps.setString(3, judge.getSpecialization().name());
            ps.executeUpdate();
        }
    }

    public void saveCourtroom(Courtroom cr) throws SQLException {
        try (Connection conn = getConnection()) {
            saveCourtroom(conn, cr);
        }
    }

    private void saveCourtroom(Connection conn, Courtroom cr) throws SQLException {
        String sql = "REPLACE INTO courtrooms (courtroom_id, room_name, high_security, jurisdiction_zone, higher_bench) VALUES (?, ?, ?, ?, ?);";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, cr.getCourtroomId());
            ps.setString(2, cr.getRoomName());
            ps.setInt(3, cr.isHighSecurity() ? 1 : 0);
            ps.setString(4, cr.getJurisdictionZone());
            ps.setInt(5, cr.isHigherBench() ? 1 : 0);
            ps.executeUpdate();
        }
    }

    public void saveSchedule(Schedule s) throws SQLException {
        try (Connection conn = getConnection()) {
            saveSchedule(conn, s);
        }
    }

    private void saveSchedule(Connection conn, Schedule s) throws SQLException {
        String sql = "REPLACE INTO schedules (schedule_id, case_id, judge_id, courtroom_id, hearing_date, start_slot, duration_slots) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?);";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, s.getScheduleId());
            ps.setString(2, s.getCaseId());
            ps.setString(3, s.getJudgeId());
            ps.setString(4, s.getCourtroomId());
            ps.setString(5, s.getDate());
            ps.setInt(6, s.getStartSlot());
            ps.setInt(7, s.getDurationSlots());
            ps.executeUpdate();
        }
    }

    public List<Case> loadCases() throws SQLException {
        List<Case> cases = new ArrayList<>();
        String sql = "SELECT * FROM cases;";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String id = rs.getString("case_id");
                String title = rs.getString("title");
                CaseType type = CaseType.fromString(rs.getString("case_type"));
                Priority priority = Priority.fromString(rs.getString("priority"));
                int duration = rs.getInt("duration_slots");
                CaseType reqSpec = CaseType.fromString(rs.getString("required_specialization"));
                CaseStatus status = CaseStatus.fromString(rs.getString("status"));
                String scheduleId = rs.getString("assigned_schedule_id");

                Case c;
                switch (type) {
                    case CIVIL:
                        double claim = rs.getDouble("dispute_amount");
                        boolean med = rs.getInt("mediation_attempted") == 1;
                        c = new CivilCase(id, title, priority, duration, claim, med);
                        break;
                    case CRIMINAL:
                        boolean inCustody = rs.getInt("in_custody") == 1;
                        boolean violent = rs.getInt("violent_offense") == 1;
                        c = new CriminalCase(id, title, priority, duration, inCustody, violent);
                        break;
                    case PROPERTY:
                        String loc = rs.getString("property_location");
                        boolean inj = rs.getInt("injunction_requested") == 1;
                        c = new PropertyCase(id, title, priority, duration, loc, inj);
                        break;
                    default:
                        continue;
                }

                c.setRequiredSpecialization(reqSpec);
                c.setStatus(status);
                c.setAssignedScheduleId(scheduleId);
                c.setJurisdictionZone(rs.getString("jurisdiction_zone"));
                c.setPreferredDate(rs.getString("preferred_date"));
                cases.add(c);
            }
        }
        return cases;
    }

    public List<Judge> loadJudges() throws SQLException {
        List<Judge> judges = new ArrayList<>();
        String sql = "SELECT * FROM judges;";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString("judge_id");
                String name = rs.getString("name");
                CaseType spec = CaseType.fromString(rs.getString("specialization"));
                judges.add(new Judge(id, name, spec));
            }
        }
        return judges;
    }

    public List<Courtroom> loadCourtrooms() throws SQLException {
        List<Courtroom> courtrooms = new ArrayList<>();
        String sql = "SELECT * FROM courtrooms;";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString("courtroom_id");
                String name = rs.getString("room_name");
                boolean highSec = rs.getInt("high_security") == 1;
                String zone = rs.getString("jurisdiction_zone");
                boolean higherBench = rs.getInt("higher_bench") == 1;
                courtrooms.add(new Courtroom(id, name, highSec, zone, higherBench));
            }
        }
        return courtrooms;
    }

    public List<Schedule> loadSchedules() throws SQLException {
        List<Schedule> schedules = new ArrayList<>();
        String sql = "SELECT * FROM schedules;";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String sId = rs.getString("schedule_id");
                String cId = rs.getString("case_id");
                String jId = rs.getString("judge_id");
                String crId = rs.getString("courtroom_id");
                String date = rs.getString("hearing_date");
                int startSlot = rs.getInt("start_slot");
                int duration = rs.getInt("duration_slots");

                schedules.add(new Schedule(sId, cId, jId, crId, date, startSlot, duration));
            }
        }
        return schedules;
    }

    public void updateCaseStatus(String caseId, CaseStatus newStatus, String scheduleId) throws SQLException {
        String sql = "UPDATE cases SET status = ?, assigned_schedule_id = ? WHERE case_id = ?;";
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newStatus.name());
            ps.setString(2, scheduleId);
            ps.setString(3, caseId);
            ps.executeUpdate();
        }
    }

    public void deleteSchedulesByCaseId(String caseId) throws SQLException {
        String sql = "DELETE FROM schedules WHERE case_id = ?;";
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, caseId);
            ps.executeUpdate();
        }
    }

    public void deleteCase(String caseId) throws SQLException {
        String deleteSchedSql = "DELETE FROM schedules WHERE case_id = ?;";
        String deleteCaseSql = "DELETE FROM cases WHERE case_id = ?;";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps1 = conn.prepareStatement(deleteSchedSql);
                 PreparedStatement ps2 = conn.prepareStatement(deleteCaseSql)) {
                ps1.setString(1, caseId);
                ps1.executeUpdate();
                ps2.setString(1, caseId);
                ps2.executeUpdate();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void saveAllToDatabase(List<Case> cases,
            Collection<Judge> judges,
            Collection<Courtroom> courtrooms,
            List<Schedule> schedules) throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                for (Judge j : judges)
                    saveJudge(conn, j);
                for (Courtroom cr : courtrooms)
                    saveCourtroom(conn, cr);
                for (Case c : cases)
                    saveCase(conn, c);
                for (Schedule s : schedules)
                    saveSchedule(conn, s);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    /**
     * Returns [totalCases, pendingCases, scheduledCases, totalJudges, totalCourtrooms] from MySQL,
     * or null if the database is unreachable.
     */
    public int[] getMenuCounts() {
        String sql = "SELECT " +
                "c.total_cases, c.pending_cases, c.scheduled_cases, " +
                "(SELECT COUNT(*) FROM judges) AS total_judges, " +
                "(SELECT COUNT(*) FROM courtrooms) AS total_rooms " +
                "FROM (" +
                "SELECT COUNT(*) AS total_cases, " +
                "COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_cases, " +
                "COALESCE(SUM(CASE WHEN status IN ('SCHEDULED', 'RESCHEDULED') THEN 1 ELSE 0 END), 0) AS scheduled_cases " +
                "FROM cases" +
                ") c;";
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return new int[]{
                        rs.getInt("total_cases"),
                        rs.getInt("pending_cases"),
                        rs.getInt("scheduled_cases"),
                        rs.getInt("total_judges"),
                        rs.getInt("total_rooms")
                };
            }
        } catch (SQLException ignored) {
            dbReachable = false;
        }
        return null;
    }
}
