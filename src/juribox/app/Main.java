package juribox.app;

import juribox.exception.CourtSchedulingException;
import juribox.exception.CourtSchedulingException.*;
import juribox.model.*;
import juribox.model.Case.*;
import juribox.service.*;

import java.io.IOException;
import java.util.*;

/*
  Module: Presentation Layer & Console Interactive Menu Interface
  Member: Lakshit
  Date: 21 November 2026 - 22 November 2026
  Topic: Console User Interface, Input Parsing, Exception Handling & Application Entry Point
 */
public class Main {
    private static final Scanner scanner = new Scanner(System.in);
    private static final CourtManager courtManager = new CourtManager("data");
    private static final String R = "\u001B[0m", B = "\u001B[1m", D = "\u001B[90m",
            C = "\u001B[94m", BC = "\u001B[93m", W = "\u001B[97m", G = "\u001B[92m", Y = "\u001B[93m", RD = "\u001B[91m";

    public static void main(String[] args) {
        String bar = C + "+============================================================+" + R;
        System.out.println("\n" + bar + "\n" + C + "| " + B + W + String.format("%10s%-48s", "", "JURIBOX  -  COURT CASE SCHEDULING SIMULATOR") + C + " |\n" + bar);
        if (courtManager.isMySqlConnected()) {
            System.out.println(G + "[JDBC OK] Connected to MySQL database." + R);
        } else {
            System.out.println(Y + "[JDBC OFFLINE] Running with local file/CSV persistence." + R);
        }

        System.out.println(BC + "Startup Data Source: 1. Load Demo Data  |  2. Load Saved (MySQL/CSV)  |  3. Empty" + R);
        System.out.print(BC + "> Choose startup mode (1-3, default 1): " + R);
        if (!scanner.hasNextLine()) return;
        String initChoice = scanner.nextLine().trim();
        if (initChoice.isEmpty() || "1".equals(initChoice)) {
            courtManager.seedDemoData();
            System.out.println(G + "[OK] Demo dataset loaded (3 Judges, 3 Rooms, 6 Cases)." + R);
        } else if ("2".equals(initChoice)) {
            try {
                courtManager.loadData();
                System.out.printf(G + "[OK] Loaded %d case(s), %d judge(s), %d courtroom(s).%s%n",
                        courtManager.getAllCases().size(), courtManager.getAllJudges().size(),
                        courtManager.getAllCourtrooms().size(), R);
            } catch (IOException e) {
                System.out.println(RD + "[WARN] Could not load saved data: " + e.getMessage() + R);
            }
        } else {
            System.out.println(D + "[OK] Starting with empty docket." + R);
        }

        // [Lakshit - 21 Nov 2026] Interactive 14-Option Command Dispatcher Loop
        boolean running = true;
        while (running) {
            printMenu();
            System.out.print(BC + "> Enter choice (1-14): " + R);
            if (!scanner.hasNextLine()) break;

            String choiceStr = scanner.nextLine().trim();
            try {
                int choice = Integer.parseInt(choiceStr);
                switch (choice) {
                    case 1: handleAddCase(); break;
                    case 2: handleViewCases(); break;
                    case 3: handleAddJudge(); break;
                    case 4: handleAddCourtroom(); break;
                    case 5: handleViewResources(); break;
                    case 6: handleAutoSchedule(); break;
                    case 7: handleDailySchedule(); break;
                    case 8: handleReschedule(); break;
                    case 9: handleSimulation(); break;
                    case 10: handleSearchAndPaginate(); break;
                    case 11: handleManageCase(); break;
                    case 12: handleCsvAndBatchImport(); break;
                    case 13: handleActivityAndDates(); break;
                    case 14:
                        courtManager.saveData();
                        System.out.println(G + "[SAVED] Schedule exported (TXT & CSV) and synchronized with MySQL. Goodbye!" + R);
                        running = false;
                        break;
                    default:
                        System.out.println(RD + "[ERROR] Please enter a number between 1 and 14." + R);
                }
            } catch (NumberFormatException e) {
                System.out.println(RD + "[ERROR] Invalid input. Enter a valid number." + R);
            } catch (Exception e) {
                System.out.println(RD + "[ERROR] " + e.getMessage() + R);
            }

            if (running) {
                System.out.print(D + "\nPress ENTER to continue..." + R);
                if (scanner.hasNextLine()) scanner.nextLine();
                else break;
            }
        }
    }

    private static void printMenu() {
        List<Case> all = courtManager.getAllCases();
        int[] dbCounts = courtManager.getDatabaseMenuCounts();
        int totalCases = (dbCounts != null) ? dbCounts[0] : all.size();
        int pendingCases = (dbCounts != null) ? dbCounts[1] : courtManager.getPendingCases().size();
        long scheduled = (dbCounts != null) ? dbCounts[2] : all.stream().filter(Case::isScheduled).count();
        int totalJudges = (dbCounts != null) ? dbCounts[3] : courtManager.getAllJudges().size();
        int totalRooms = (dbCounts != null) ? dbCounts[4] : courtManager.getAllCourtrooms().size();
        String bar = C + "+======================================================================+" + R;
        String sep = C + "+----------------------------------------------------------------------+" + R;
        String stats = String.format("Cases: %d | Pending: %d | Scheduled: %d | Judges: %d | Rooms: %d",
                totalCases, pendingCases, scheduled, totalJudges, totalRooms);
        System.out.printf("\n%s\n%s| %s%-68s%s |\n%s| %s%-68s%s |\n%s\n", bar, C, B + W, "COURT SCHEDULER MENU", C, C, D, stats, C, sep);
        String[][] rows = {
                {" 1.", "Add New Case", " 8.", "Reschedule a Case"},
                {" 2.", "View All Cases", " 9.", "Live Court Simulation"},
                {" 3.", "Add Judge", "10.", "Search & Filter Cases (Paged)"},
                {" 4.", "Add Courtroom", "11.", "Manage Case (Edit/Done/Del)"},
                {" 5.", "View Judges & Courtrooms", "12.", "CSV & Batch Import/Export"},
                {" 6.", "Schedule Cases Automatically", "13.", "Activity Log & Court Dates"},
                {" 7.", "Daily Schedule & 2D Grid", "14.", "Save & Exit"}
        };
        for (String[] r : rows) {
            System.out.printf(C + "| " + BC + "%s " + W + "%-28s" + C + "| " + BC + "%s " + W + "%-31s" + C + "|" + R + "\n", r[0], r[1], r[2], r[3]);
        }
        System.out.println(bar);
    }

    private static void handleAddCase() throws DuplicateEntityException {
        System.out.print(BC + "> Enter Case ID (e.g. C107): " + R);
        String id = scanner.nextLine().trim().toUpperCase();
        System.out.print(BC + "> Enter Case Title: " + R);
        String title = scanner.nextLine().trim();
        System.out.print(BC + "> Case Type (1. Civil, 2. Criminal, 3. Property): " + R);
        CaseType type = parseCaseTypeChoice(scanner.nextLine().trim());

        System.out.print(BC + "> Priority (1. High, 2. Medium, 3. Low): " + R);
        Priority priority = parsePriorityChoice(scanner.nextLine().trim());

        System.out.print(BC + "> Duration in slots (1-" + CourtManager.MAX_DAILY_SLOTS + "): " + R);
        int dur = Integer.parseInt(scanner.nextLine().trim());
        if (dur < 1 || dur > CourtManager.MAX_DAILY_SLOTS) {
            throw new IllegalArgumentException("Duration must be between 1 and " + CourtManager.MAX_DAILY_SLOTS + " slots.");
        }

        Case c;
        if (type == CaseType.CIVIL) {
            System.out.print(BC + "> Claim amount ($): " + R);
            double claim = Double.parseDouble(scanner.nextLine().trim());
            if (claim < 0) {
                throw new IllegalArgumentException("Claim amount cannot be negative.");
            }
            System.out.print(BC + "> Has mediation been attempted? (Y/N): " + R);
            boolean mediation = scanner.nextLine().trim().equalsIgnoreCase("Y");
            c = new CivilCase(id, title, priority, dur, claim, mediation);
        } else if (type == CaseType.CRIMINAL) {
            System.out.print(BC + "> Is accused in custody? (Y/N): " + R);
            boolean inCustody = scanner.nextLine().trim().equalsIgnoreCase("Y");
            System.out.print(BC + "> Is it a violent offense? (Y/N): " + R);
            boolean violent = scanner.nextLine().trim().equalsIgnoreCase("Y");
            c = new CriminalCase(id, title, priority, dur, inCustody, violent);
        } else {
            System.out.print(BC + "> Property location: " + R);
            String location = scanner.nextLine().trim();
            System.out.print(BC + "> Is an injunction/stay requested? (Y/N): " + R);
            boolean injunction = scanner.nextLine().trim().equalsIgnoreCase("Y");
            c = new PropertyCase(id, title, priority, dur, location, injunction);
        }
        courtManager.addCase(c);
        System.out.println(G + "[OK] Case " + id + " registered as PENDING." + R);
    }

    private static CaseType parseCaseTypeChoice(String input) {
        switch (Integer.parseInt(input)) {
            case 1: return CaseType.CIVIL;
            case 2: return CaseType.CRIMINAL;
            case 3: return CaseType.PROPERTY;
            default: throw new IllegalArgumentException("Choose 1 (Civil), 2 (Criminal), or 3 (Property).");
        }
    }

    private static Priority parsePriorityChoice(String input) {
        switch (Integer.parseInt(input)) {
            case 1: return Priority.HIGH;
            case 2: return Priority.MEDIUM;
            case 3: return Priority.LOW;
            default: throw new IllegalArgumentException("Choose 1 (High), 2 (Medium), or 3 (Low).");
        }
    }

    private static void handleViewCases() {
        System.out.println("\n" + B + BC + ">> ALL REGISTERED CASES" + R);
        List<Case> cases = courtManager.getAllCases();
        if (cases.isEmpty()) { System.out.println(D + "No cases registered." + R); return; }
        String line = C + "+--------+----------------------------+----------+----------+-------+-------------+---------------+" + R;
        System.out.println(line);
        System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-26s " + C + "| " + B + W + "%-8s " + C + "| " + B + W + "%-8s " + C + "| " + B + W + "%-5s " + C + "| " + B + W + "%-11s " + C + "| " + B + W + "%-13s " + C + "|" + R + "\n",
                "ID", "Title", "Type", "Priority", "Slots", "Status", "Schedule");
        System.out.println(line);
        for (Case c : cases) {
            String title = c.getTitle().length() > 26 ? c.getTitle().substring(0, 23) + "..." : c.getTitle();
            String pc = c.getPriority() == Priority.HIGH ? RD : c.getPriority() == Priority.MEDIUM ? Y : G;
            String sc = c.getStatus() == CaseStatus.PENDING ? Y : c.getStatus() == CaseStatus.SCHEDULED ? G : "\u001B[96m";
            String sched = c.getAssignedScheduleId() != null ? c.getAssignedScheduleId() : "-";
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-26s " + C + "| " + R + "%-8s " + C + "| " + pc + "%-8s " + C + "| " + R + "%-5d " + C + "| " + sc + "%-11s " + C + "| " + (sched.equals("-") ? D : BC) + "%-13s " + C + "|" + R + "\n",
                    c.getCaseId(), title, c.getCaseType().getDisplayName(), c.getPriority().getDisplayName(),
                    c.getDurationSlots(), c.getStatus().name(), sched);
        }
        System.out.println(line);
    }

    private static void handleAddJudge() throws DuplicateEntityException {
        System.out.print(BC + "> Enter Judge ID (e.g. J04): " + R);
        String id = scanner.nextLine().trim().toUpperCase();
        System.out.print(BC + "> Enter Judge Full Name: " + R);
        String name = scanner.nextLine().trim();
        System.out.print(BC + "> Specialization (1. Civil, 2. Criminal, 3. Property): " + R);
        CaseType spec = parseCaseTypeChoice(scanner.nextLine().trim());
        courtManager.addJudge(new Judge(id, name, spec));
        System.out.println(G + "[OK] Judge " + name + " (" + id + ") registered in " + spec.getDisplayName() + "." + R);
    }

    private static void handleAddCourtroom() throws DuplicateEntityException {
        System.out.print(BC + "> Enter Courtroom ID (e.g. CR04): " + R);
        String id = scanner.nextLine().trim().toUpperCase();
        System.out.print(BC + "> Enter Room Name/Number: " + R);
        String name = scanner.nextLine().trim();
        System.out.print(BC + "> Is this a High-Security courtroom? (Y/N): " + R);
        courtManager.addCourtroom(new Courtroom(id, name, scanner.nextLine().trim().equalsIgnoreCase("Y")));
        System.out.println(G + "[OK] Courtroom " + id + " registered." + R);
    }

    private static void handleViewResources() {
        System.out.println("\n" + B + BC + ">> JUDGES" + R);
        String jLine = C + "+--------+--------------------------+----------------+--------------+" + R;
        System.out.println(jLine + "\n" + String.format(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-24s " + C + "| " + B + W + "%-14s " + C + "| " + B + W + "%-12s " + C + "|" + R, "ID", "Name", "Specialization", "Active Cases") + "\n" + jLine);
        for (Judge j : courtManager.getAllJudges()) {
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-24s " + C + "| " + R + "%-14s " + C + "| " + R + "%-12d " + C + "|" + R + "\n",
                    j.getJudgeId(), j.getName(), j.getSpecialization().getDisplayName(), j.getAssignedScheduleIds().size());
        }
        System.out.println(jLine + "\n\n" + B + BC + ">> COURTROOMS" + R);
        String rLine = C + "+--------+------------------------------+---------------+--------------+" + R;
        System.out.println(rLine + "\n" + String.format(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-28s " + C + "| " + B + W + "%-13s " + C + "| " + B + W + "%-12s " + C + "|" + R, "ID", "Room Name", "Security", "Active Cases") + "\n" + rLine);
        for (Courtroom cr : courtManager.getAllCourtrooms()) {
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-28s " + C + "| " + (cr.isHighSecurity() ? RD : G) + "%-13s " + C + "| " + R + "%-12d " + C + "|" + R + "\n",
                    cr.getCourtroomId(), cr.getRoomName(), cr.isHighSecurity() ? "High Security" : "Standard", cr.getAssignedScheduleIds().size());
        }
        System.out.println(rLine);
    }

    private static void handleAutoSchedule() {
        System.out.println("\n" + B + BC + ">> AUTO-SCHEDULER" + R);
        System.out.println("  1. Urgency-First (Priority & Polymorphic Score)");
        System.out.println("  2. Throughput-First (Shortest Hearing First)");
        System.out.print(BC + "> Select strategy (1-2, default 1): " + R);
        String choice = scanner.nextLine().trim();
        SchedulingStrategy strategy = "2".equals(choice)
                ? new SchedulingStrategy.ShortestDurationStrategy()
                : new SchedulingStrategy.UrgencyFirstStrategy();
        System.out.println(D + "Running auto-scheduler (" + strategy.getStrategyName() + ")..." + R);
        List<Schedule> scheduled = courtManager.schedulePendingCases(strategy);
        System.out.printf(G + "[OK] Successfully scheduled %d case(s)!" + R + "\n", scheduled.size());
        for (Schedule s : scheduled) System.out.println("  " + BC + s + R);

        List<String> conflicts = courtManager.detectConflicts();
        if (conflicts.isEmpty()) {
            System.out.println(G + "[OK] [Internal Check] 0 scheduling conflicts detected. All assignments are verified safe." + R);
        } else {
            System.out.printf(RD + "[WARN] [Internal Check] %d conflict(s) detected:\n" + R, conflicts.size());
            for (String err : conflicts) System.out.println(RD + "  - " + err + R);
        }
        System.out.print(courtManager.getFormattedStatistics());
    }

    private static void handleDailySchedule() {
        String defaultDate = courtManager.getDefaultCourtDate();
        System.out.println(D + "  Available court dates: " + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Enter Date (YYYY-MM-DD, default " + defaultDate + "): " + R);
        String date = scanner.nextLine().trim();
        if (date.isEmpty()) date = defaultDate;
        System.out.print(courtManager.formatDailySchedule(date));
        System.out.print(courtManager.formatTimetableGrid(date));
        System.out.print(courtManager.getFormattedStatistics());
    }

    private static void handleReschedule() throws EntityNotFoundException, CourtSchedulingException {
        String defaultDate = courtManager.getDefaultCourtDate();
        System.out.print(BC + "> Enter Case ID to reschedule: " + R);
        String caseId = scanner.nextLine().trim().toUpperCase();
        System.out.println(D + "  Available court dates: " + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Enter Target Date (YYYY-MM-DD, default " + defaultDate + "): " + R);
        String date = scanner.nextLine().trim();
        if (date.isEmpty()) date = defaultDate;
        System.out.print(BC + "> Enter New Start Slot (1-" + CourtManager.MAX_DAILY_SLOTS + "): " + R);
        Schedule updated = courtManager.rescheduleCase(caseId, date, Integer.parseInt(scanner.nextLine().trim()), null, null);
        System.out.println(G + "[OK] Case rescheduled: " + updated + R);
    }

    private static void handleSimulation() {
        String defaultDate = courtManager.getDefaultCourtDate();
        System.out.println(D + "  Available court dates: " + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Enter date to simulate (default " + defaultDate + "): " + R);
        String date = scanner.nextLine().trim();
        if (date.isEmpty()) date = defaultDate;
        System.out.println(D + "  (Tip: Press ENTER during simulation to interrupt and adjourn early.)" + R);
        courtManager.simulateCourtDay(date, 400);
    }

    private static void handleSearchAndPaginate() {
        System.out.println("\n" + B + BC + ">> STREAM CASE SEARCH & PAGINATED EXPLORER" + R);
        System.out.println(D + "  Active case types in docket: " + courtManager.getDistinctActiveCaseTypes() + R);
        System.out.print(BC + "> Keyword (ID/title/details, blank for all): " + R);
        String kw = scanner.nextLine().trim();
        System.out.print(BC + "> Filter Type (CIVIL/CRIMINAL/PROPERTY, blank for all): " + R);
        String typeStr = scanner.nextLine().trim();
        CaseType typeFilter = typeStr.isEmpty() ? null : CaseType.fromString(typeStr);

        System.out.print(BC + "> Filter Priority (HIGH/MEDIUM/LOW, blank for all): " + R);
        String priStr = scanner.nextLine().trim();
        Priority priFilter = priStr.isEmpty() ? null : Priority.fromString(priStr);

        System.out.print(BC + "> Filter Status (PENDING/SCHEDULED/RESCHEDULED/COMPLETED/CANCELLED, blank for all): " + R);
        String stStr = scanner.nextLine().trim();
        CaseStatus statusFilter = stStr.isEmpty() ? null : CaseStatus.fromString(stStr);

        int page = 1;
        final int pageSize = 4;
        while (true) {
            PageResult<Case> result = courtManager.searchCases(kw, typeFilter, priFilter, statusFilter, page, pageSize);
            System.out.printf("%n%sShowing Page %d/%d (%d total match(es))%s%n",
                    BC, result.getPageNumber(), result.getTotalPages(), result.getTotalItems(), R);
            if (result.getItems().isEmpty()) {
                System.out.println(D + "  No matching cases." + R);
                break;
            }
            for (Case c : result.getItems()) {
                System.out.println("  " + c + " | Score: " + String.format("%.2f", c.calculateUrgencyScore()));
            }
            if (!result.hasNext() && !result.hasPrevious()) break;
            System.out.print(D + "  [N]ext, [P]rev, or ENTER to return: " + R);
            String nav = scanner.nextLine().trim().toUpperCase();
            if ("N".equals(nav) && result.hasNext()) page++;
            else if ("P".equals(nav) && result.hasPrevious()) page--;
            else break;
        }
    }

    private static void handleManageCase() throws EntityNotFoundException {
        System.out.println("\n" + B + BC + ">> MANAGE CASE LIFECYCLE" + R);
        System.out.print(BC + "> Enter Case ID: " + R);
        String id = scanner.nextLine().trim().toUpperCase();
        Case c = courtManager.searchCase(id);
        System.out.println("  Current: " + c);
        System.out.println("  1. Update Title / Priority  |  2. Mark Completed  |  3. Cancel Case  |  4. Delete Permanently");
        System.out.print(BC + "> Choose action (1-4): " + R);
        int action = Integer.parseInt(scanner.nextLine().trim());
        switch (action) {
            case 1:
                System.out.print(BC + "> New Title (blank to keep current): " + R);
                String newTitle = scanner.nextLine().trim();
                System.out.print(BC + "> New Priority (1. High, 2. Medium, 3. Low, blank to keep): " + R);
                String priInput = scanner.nextLine().trim();
                Priority newPri = priInput.isEmpty() ? null : parsePriorityChoice(priInput);
                courtManager.updateCaseDetails(id, newTitle, newPri);
                System.out.println(G + "[OK] Updated case " + id + "." + R);
                break;
            case 2:
                courtManager.completeCase(id);
                System.out.println(G + "[OK] Case " + id + " marked COMPLETED." + R);
                break;
            case 3:
                courtManager.cancelCase(id);
                System.out.println(Y + "[OK] Case " + id + " cancelled and booked slots released." + R);
                break;
            case 4:
                courtManager.deleteCase(id);
                System.out.println(RD + "[OK] Case " + id + " deleted permanently." + R);
                break;
            default:
                throw new IllegalArgumentException("Choose an action between 1 and 4.");
        }
    }

    private static void handleCsvAndBatchImport() throws IOException {
        System.out.println("\n" + B + BC + ">> CSV & STREAMTOKENIZER IMPORT/EXPORT" + R);
        System.out.println("  1. Export All Data to CSV (data/*.csv)");
        System.out.println("  2. Import Data from CSV (data/*.csv)");
        System.out.println("  3. Bulk Import Cases via StreamTokenizer (text file)");
        System.out.print(BC + "> Select option (1-3): " + R);
        int opt = Integer.parseInt(scanner.nextLine().trim());
        if (opt == 1) {
            courtManager.exportToCsv();
            System.out.println(G + "[OK] Exported judges.csv, courtrooms.csv, cases.csv, schedules.csv to data/." + R);
        } else if (opt == 2) {
            int count = courtManager.importFromCsv();
            System.out.println(G + "[OK] Imported " + count + " record(s) from CSV." + R);
        } else if (opt == 3) {
            System.out.print(BC + "> Enter batch file path (e.g. data/batch_cases.txt): " + R);
            String path = scanner.nextLine().trim();
            int imported = courtManager.importCasesWithTokenizer(path);
            System.out.println(G + "[OK] StreamTokenizer imported " + imported + " case(s)." + R);
        } else {
            throw new IllegalArgumentException("Choose 1, 2, or 3.");
        }
    }

    private static void handleActivityAndDates() {
        System.out.print(courtManager.formatRecentActivityLog());
        System.out.println(BC + "  Active Court Dates: " + W + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Add a new court date (YYYY-MM-DD, or ENTER to skip): " + R);
        String newDate = scanner.nextLine().trim();
        if (!newDate.isEmpty()) {
            boolean added = courtManager.addCourtDate(newDate);
            System.out.println(added
                    ? G + "[OK] Added court date " + newDate + " (all judges/rooms initialized)." + R
                    : Y + "[INFO] Date " + newDate + " is already active." + R);
        }
    }
}
