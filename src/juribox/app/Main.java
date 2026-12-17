package juribox.app;

import juribox.exception.CourtSchedulingException;
import juribox.exception.CourtSchedulingException.*;
import juribox.model.*;
import juribox.model.Case.*;
import juribox.service.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/*
  Module: Presentation Layer & Console Interactive Menu Interface
  Member: Lakshit
  Date: 21 November 2026 - 22 November 2026
  Topic: Console User Interface, Input Parsing, Exception Handling & Application Entry Point
 */
public class Main {
    private static final Scanner scanner = new Scanner(System.in);
    private static CourtManager courtManager;
    private static final String R = "\u001B[0m", B = "\u001B[1m", D = "\u001B[90m",
            C = "\u001B[94m", BC = "\u001B[93m", W = "\u001B[97m", G = "\u001B[92m", Y = "\u001B[93m", RD = "\u001B[91m";

    public static void main(String[] args) {
        String bar = C + "+============================================================+" + R;
        System.out.println("\n" + bar + "\n" + C + "| " + B + W + String.format("%10s%-48s", "", "JURIBOX  -  COURT CASE SCHEDULING SIMULATOR") + C + " |\n" + bar);
        courtManager = new CourtManager("data");
        if (courtManager.isMySqlConnected()) {
            System.out.println(G + "[JDBC OK] Connected to MySQL database." + R);
        } else {
            System.out.println(Y + "[JDBC OFFLINE] Running with local file/CSV persistence." + R);
        }

        System.out.println(BC + "Startup Data Source: 1. Load Saved (MySQL/CSV)  |  2. Empty" + R);
        System.out.print(BC + "> Choose startup mode (1-2, default 1): " + R);
        if (!scanner.hasNextLine()) return;
        String initChoice = scanner.nextLine().trim();
        if (initChoice.isEmpty() || "1".equals(initChoice)) {
            try {
                courtManager.loadData();
                System.out.printf(G + "[OK] Loaded %d case(s), %d judge(s), %d courtroom(s).%s%n",
                        courtManager.getAllCases().size(), courtManager.getAllJudges().size(),
                        courtManager.getAllCourtrooms().size(), R);
            } catch (IOException e) {
                System.out.println(RD + "[WARN] Could not load saved data: " + e.getMessage() + R);
            }
        } else {
            if (!"2".equals(initChoice)) {
                System.out.println(Y + "[WARN] Invalid option '" + initChoice + "'. Starting with empty docket." + R);
            } else {
                System.out.println(D + "[OK] Starting with empty docket." + R);
            }
        }

        // [Lakshit - 21 Nov 2026] Interactive 12-Option Command Dispatcher Loop
        boolean running = true;
        while (running) {
            printMenu();
            System.out.print(BC + "> Enter choice (1-12): " + R);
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
                    case 7: handleReschedule(); break;
                    case 8: handleSimulation(); break;
                    case 9: handleSearchAndPaginate(); break;
                    case 10: handleManageCase(); break;
                    case 11: handleCsvAndBatchImport(); break;
                    case 12:
                        courtManager.saveData();
                        System.out.println(G + "[SAVED] Schedule exported (TXT & CSV) and synchronized with MySQL. Goodbye!" + R);
                        running = false;
                        break;
                    default:
                        System.out.println(RD + "[ERROR] Please enter a number between 1 and 12." + R);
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
        int[] counts = courtManager.getMenuCounts();
        String bar = C + "+======================================================================+" + R;
        String sep = C + "+----------------------------------------------------------------------+" + R;
        String stats = String.format("Cases: %d | Pending: %d | Scheduled: %d | Judges: %d | Rooms: %d",
                counts[0], counts[1], counts[2], counts[3], counts[4]);
        System.out.printf("\n%s\n%s| %s%-68s%s |\n%s| %s%-68s%s |\n%s\n", bar, C, B + W, "COURT SCHEDULER MENU", C, C, D, stats, C, sep);
        String[][] rows = {
                {" 1.", "Add New Case", " 7.", "Reschedule a Case"},
                {" 2.", "View All Cases", " 8.", "Live Court Simulation"},
                {" 3.", "Add Judge", " 9.", "Search & Filter Cases (Paged)"},
                {" 4.", "Add Courtroom", "10.", "Manage Case (Edit/Done/Del)"},
                {" 5.", "View Judges & Courtrooms", "11.", "CSV & Batch Import/Export"},
                {" 6.", "Schedule Cases Automatically", "12.", "Save & Exit"}
        };
        for (String[] r : rows) {
            System.out.printf(C + "| " + BC + "%s " + W + "%-28s" + C + "| " + BC + "%s " + W + "%-31s" + C + "|" + R + "\n", r[0], r[1], r[2], r[3]);
        }
        System.out.println(bar);
    }

    private static void handleAddCase() throws DuplicateEntityException {
        String id = readNonEmpty("> Enter Case ID (e.g. C107): ").toUpperCase();
        String title = readNonEmpty("> Enter Case Title: ");
        int t = readIntInRange("> Case Type (1. Civil, 2. Criminal, 3. Property): ", 1, 3);
        CaseType type = (t == 1) ? CaseType.CIVIL : (t == 2) ? CaseType.CRIMINAL : CaseType.PROPERTY;

        int p = readIntInRange("> Priority (1. High, 2. Medium, 3. Low): ", 1, 3);
        Priority priority = (p == 1) ? Priority.HIGH : (p == 2) ? Priority.MEDIUM : Priority.LOW;

        int dur = readIntInRange("> Duration in slots (1-" + CourtManager.MAX_DAILY_SLOTS + "): ", 1, CourtManager.MAX_DAILY_SLOTS);

        Case c;
        if (type == CaseType.CIVIL) {
            double amount = readPositiveDouble("> Claim amount ($): ");
            boolean medAttempted = readYesNo("> Has mediation already been attempted? (Y/N): ");
            c = new CivilCase(id, title, priority, dur, amount, medAttempted);
        } else if (type == CaseType.CRIMINAL) {
            boolean inCustody = readYesNo("> Is accused in custody? (Y/N): ");
            boolean violent = readYesNo("> Is this a violent/high-risk offense? (Y/N): ");
            c = new CriminalCase(id, title, priority, dur, inCustody, violent);
        } else {
            String propLoc = readNonEmpty("> Property location: ");
            boolean injunction = readYesNo("> Is an emergency stay/injunction requested? (Y/N): ");
            c = new PropertyCase(id, title, priority, dur, propLoc, injunction);
        }

        System.out.print(BC + "> Territorial Jurisdiction / Bench Zone (e.g. North, South, Central, or ENTER for ANY): " + R);
        String zone = scanner.nextLine().trim();
        if (!zone.isEmpty()) c.setJurisdictionZone(zone);

        System.out.print(BC + "> Preferred Hearing Date (YYYY-MM-DD, or ENTER for auto): " + R);
        String prefDate = scanner.nextLine().trim();
        if (!prefDate.isEmpty()) {
            courtManager.addCourtDate(prefDate);
            c.setPreferredDate(prefDate);
        }

        courtManager.addCase(c);
        System.out.println(G + "[OK] Case " + id + " registered as PENDING (Zone: " + c.getJurisdictionZone()
                + (c.requiresHigherBench() ? ", Higher Bench Required" : "") + ")." + R);
    }

    private static String requireNonEmptyInput(String raw, String fieldName) {
        String trimmed = (raw == null) ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }
        return trimmed;
    }

    private static int parseIntInput(String raw, String fieldName) {
        String value = requireNonEmptyInput(raw, fieldName);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid whole number.");
        }
    }

    private static double parseDoubleInput(String raw, String fieldName) {
        String value = requireNonEmptyInput(raw, fieldName);
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed)) {
                throw new IllegalArgumentException(fieldName + " must be a finite number.");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldName + " must be a valid number.");
        }
    }

    private static String parseDateOrDefault(String raw, String defaultDate) {
        String value = (raw == null) ? "" : raw.trim();
        if (value.isEmpty()) {
            return defaultDate;
        }
        try {
            return LocalDate.parse(value).toString();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Date must be in YYYY-MM-DD format.");
        }
    }

    private static String truncateText(String value, int maxLen) {
        if (value == null) return "";
        return value.length() > maxLen ? value.substring(0, maxLen - 3) + "..." : value;
    }

    private static CaseType parseCaseTypeChoice(String input) {
        switch (parseIntInput(input, "Case type choice")) {
            case 1: return CaseType.CIVIL;
            case 2: return CaseType.CRIMINAL;
            case 3: return CaseType.PROPERTY;
            default: throw new IllegalArgumentException("Choose 1 (Civil), 2 (Criminal), or 3 (Property).");
        }
    }

    private static Priority parsePriorityChoice(String input) {
        switch (parseIntInput(input, "Priority choice")) {
            case 1: return Priority.HIGH;
            case 2: return Priority.MEDIUM;
            case 3: return Priority.LOW;
            default: throw new IllegalArgumentException("Choose 1 (High), 2 (Medium), or 3 (Low).");
        }
    }

    private static void handleViewCases() {
        System.out.println("\n" + B + BC + ">> ALL REGISTERED CASES (Ranked by Priority & Urgency)" + R);
        List<Case> cases = new ArrayList<>(courtManager.getAllCases());
        if (cases.isEmpty()) { System.out.println(D + "No cases registered." + R); return; }
        cases.sort(Comparator.comparingDouble(Case::calculateUrgencyScore).reversed()
                .thenComparing((Case c) -> c.getPriority().getWeight(), Comparator.reverseOrder())
                .thenComparing(Case::getCaseId));
        String line = C + "+--------+----------------------------+----------+----------+---------+-------+-------------+--------------------+------------+---------------+" + R;
        System.out.println(line);
        System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-26s " + C + "| " + B + W + "%-8s " + C + "| " + B + W + "%-8s " + C + "| " + B + W + "%-7s " + C + "| " + B + W + "%-5s " + C + "| " + B + W + "%-11s " + C + "| " + B + W + "%-18s " + C + "| " + B + W + "%-10s " + C + "| " + B + W + "%-13s " + C + "|" + R + "\n",
                "ID", "Title", "Type", "Priority", "Urgency", "Slots", "Status", "Hearing", "Zone", "Schedule");
        System.out.println(line);
        for (Case c : cases) {
            String title = truncateText(c.getTitle(), 26);
            String pc = c.getPriority() == Priority.HIGH ? RD : c.getPriority() == Priority.MEDIUM ? Y : G;
            String sc;
            if (c.getStatus() == CaseStatus.PENDING) sc = Y;
            else if (c.getStatus() == CaseStatus.SCHEDULED || c.getStatus() == CaseStatus.COMPLETED) sc = G;
            else if (c.getStatus() == CaseStatus.CANCELLED) sc = RD;
            else sc = "\u001B[96m";
            Schedule assigned = courtManager.getScheduleForCase(c.getCaseId());
            String hearing = assigned != null
                    ? assigned.getDate() + " S" + assigned.getStartSlot()
                            + (assigned.getDurationSlots() > 1 ? "-S" + assigned.getEndSlot() : "")
                    : (c.getPreferredDate() != null ? "Pref:" + c.getPreferredDate() : "-");
            if (hearing.length() > 18) hearing = hearing.substring(0, 18);
            String sched = c.getAssignedScheduleId() != null ? c.getAssignedScheduleId() : "-";
            String zone = truncateText(c.getJurisdictionZone(), 10);
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-26s " + C + "| " + R + "%-8s " + C + "| " + pc + "%-8s " + C + "| " + BC + "%-7.2f " + C + "| " + R + "%-5d " + C + "| " + sc + "%-11s " + C + "| " + (hearing.equals("-") ? D : R) + "%-18s " + C + "| " + R + "%-10s " + C + "| " + (sched.equals("-") ? D : BC) + "%-13s " + C + "|" + R + "\n",
                    c.getCaseId(), title, c.getCaseType().getDisplayName(), c.getPriority().getDisplayName(),
                    c.calculateUrgencyScore(), c.getDurationSlots(), c.getStatus().name(), hearing, zone, sched);
        }
        System.out.println(line);
    }

    private static void handleAddJudge() throws DuplicateEntityException {
        String id = readNonEmpty("> Enter Judge ID (e.g. J04): ").toUpperCase();
        String name = readNonEmpty("> Enter Judge Full Name: ");
        int s = readIntInRange("> Specialization (1. Civil, 2. Criminal, 3. Property): ", 1, 3);
        CaseType spec = (s == 1) ? CaseType.CIVIL : (s == 2) ? CaseType.CRIMINAL : CaseType.PROPERTY;
        courtManager.addJudge(new Judge(id, name, spec));
        System.out.println(G + "[OK] Judge " + name + " (" + id + ") registered in " + spec.getDisplayName() + "." + R);
    }

    private static void handleAddCourtroom() throws DuplicateEntityException {
        String id = readNonEmpty("> Enter Courtroom ID (e.g. CR04): ").toUpperCase();
        String name = readNonEmpty("> Enter Room Name/Number: ");
        boolean highSec = readYesNo("> Is this a High-Security courtroom? (Y/N): ");
        System.out.print(BC + "> Territorial Zone / Bench Location (e.g. North, South, Central): " + R);
        String zone = scanner.nextLine().trim();
        if (zone.isEmpty()) zone = "Central";
        boolean higherBench = readYesNo("> Is this a Designated Higher Bench (for high-value claims)? (Y/N): ");
        courtManager.addCourtroom(new Courtroom(id, name, highSec, zone, higherBench));
        System.out.println(G + "[OK] Courtroom " + id + " registered (Zone: " + zone + ")." + R);
    }

    private static void handleViewResources() {
        System.out.println("\n" + B + BC + ">> JUDGES" + R);
        String jLine = C + "+--------+--------------------------+----------------+--------------+" + R;
        System.out.println(jLine + "\n" + String.format(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-24s " + C + "| " + B + W + "%-14s " + C + "| " + B + W + "%-12s " + C + "|" + R, "ID", "Name", "Specialization", "Active Cases") + "\n" + jLine);
        for (Judge j : courtManager.getAllJudges()) {
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-24s " + C + "| " + R + "%-14s " + C + "| " + R + "%-12d " + C + "|" + R + "\n",
                    j.getJudgeId(), truncateText(j.getName(), 24), j.getSpecialization().getDisplayName(), j.getAssignedScheduleIds().size());
        }
        System.out.println(jLine + "\n\n" + B + BC + ">> COURTROOMS" + R);
        String rLine = C + "+--------+------------------------------+---------------+------------+--------+--------------+" + R;
        System.out.println(rLine + "\n" + String.format(C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-28s " + C + "| " + B + W + "%-13s " + C + "| " + B + W + "%-10s " + C + "| " + B + W + "%-6s " + C + "| " + B + W + "%-12s " + C + "|" + R, "ID", "Room Name", "Security", "Zone", "Bench", "Active Cases") + "\n" + rLine);
        for (Courtroom cr : courtManager.getAllCourtrooms()) {
            System.out.printf(C + "| " + B + W + "%-6s " + C + "| " + R + "%-28s " + C + "| " + (cr.isHighSecurity() ? RD : G) + "%-13s " + C + "| " + R + "%-10s " + C + "| " + R + "%-6s " + C + "| " + R + "%-12d " + C + "|" + R + "\n",
                    cr.getCourtroomId(), truncateText(cr.getRoomName(), 28), cr.isHighSecurity() ? "High Security" : "Standard",
                    truncateText(cr.getJurisdictionZone(), 10), cr.isHigherBench() ? "Higher" : "Local", cr.getAssignedScheduleIds().size());
        }
        System.out.println(rLine);
    }

    private static void handleAutoSchedule() {
        System.out.println("\n" + B + BC + ">> AUTO-SCHEDULER" + R);
        System.out.println(D + "Active Hearing Dates: " + courtManager.getCourtDates() + R);
        System.out.print(BC + "> Add new hearing date? (YYYY-MM-DD, or ENTER to continue): " + R);
        String newDate = scanner.nextLine().trim();
        if (!newDate.isEmpty()) {
            courtManager.addCourtDate(newDate);
            System.out.println(G + "[OK] Added hearing date: " + newDate + R);
        }
        System.out.println("  1. Urgency-First (Priority & Polymorphic Score)");
        System.out.println("  2. Throughput-First (Shortest Hearing First)");
        System.out.print(BC + "> Select strategy (1-2, default 1): " + R);
        String choice = scanner.nextLine().trim();
        SchedulingStrategy strategy;
        if (choice.isEmpty() || "1".equals(choice)) {
            strategy = new SchedulingStrategy.UrgencyFirstStrategy();
        } else if ("2".equals(choice)) {
            strategy = new SchedulingStrategy.ShortestDurationStrategy();
        } else {
            throw new IllegalArgumentException("Choose 1 or 2 (or leave blank for default 1).");
        }
        System.out.println(D + "Running auto-scheduler (" + strategy.getStrategyName() + ")..." + R);
        List<Schedule> scheduled = courtManager.schedulePendingCases(strategy);
        System.out.printf(G + "[OK] Successfully scheduled %d case(s)!" + R + "\n", scheduled.size());
        for (Schedule s : scheduled) {
            Case scheduledCase = courtManager.getAllCases().stream()
                    .filter(cs -> cs.getCaseId().equals(s.getCaseId())).findFirst().orElse(null);
            double score = (scheduledCase != null) ? scheduledCase.calculateUrgencyScore() : 0.0;
            System.out.printf("  " + BC + "[Urgency %.2f] %s" + R + "\n", score, s);
        }

        List<Case> stillPending = courtManager.getPendingCases();
        if (!stillPending.isEmpty()) {
            System.out.println(Y + "\n[NOTICE] " + stillPending.size() + " case(s) could not be scheduled:" + R);
            for (Case pendingCase : stillPending) {
                String reason = courtManager.diagnoseUnscheduledCase(pendingCase);
                System.out.println(Y + "  - " + pendingCase.getCaseId() + ": "
                        + (reason != null ? reason : "All available calendar days are full.") + R);
            }
        }

        List<String> conflicts = courtManager.detectConflicts();
        if (conflicts.isEmpty()) {
            System.out.println(G + "[OK] [Internal Check] 0 scheduling conflicts detected. All assignments are verified safe." + R);
        } else {
            System.out.printf(RD + "[WARN] [Internal Check] %d conflict(s) detected:\n" + R, conflicts.size());
            for (String err : conflicts) System.out.println(RD + "  - " + err + R);
        }
        System.out.print(courtManager.getFormattedStatistics());
    }

    private static void handleReschedule() throws EntityNotFoundException, CourtSchedulingException {
        String defaultDate = courtManager.getDefaultCourtDate();
        String caseId = readNonEmpty("> Enter Case ID to reschedule: ").toUpperCase();
        System.out.println(D + "  Available court dates: " + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Enter Target Date (YYYY-MM-DD, default " + defaultDate + "): " + R);
        String date = parseDateOrDefault(scanner.nextLine(), defaultDate);
        int startSlot = readIntInRange("> Enter New Start Slot (1-" + CourtManager.MAX_DAILY_SLOTS + "): ", 1, CourtManager.MAX_DAILY_SLOTS);
        System.out.print(BC + "> Target Judge ID (blank to keep current): " + R);
        String targetJudge = scanner.nextLine().trim().toUpperCase();
        System.out.print(BC + "> Target Courtroom ID (blank to keep current): " + R);
        String targetRoom = scanner.nextLine().trim().toUpperCase();
        Schedule updated = courtManager.rescheduleCase(
                caseId, date, startSlot,
                targetJudge.isEmpty() ? null : targetJudge,
                targetRoom.isEmpty() ? null : targetRoom);
        System.out.println(G + "[OK] Case rescheduled: " + updated + R);
    }

    private static void handleSimulation() {
        String defaultDate = courtManager.getDefaultCourtDate();
        System.out.println(D + "  Available court dates: " + String.join(", ", courtManager.getCourtDates()) + R);
        System.out.print(BC + "> Enter date to simulate (default " + defaultDate + "): " + R);
        String date = parseDateOrDefault(scanner.nextLine(), defaultDate);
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
        String id = requireNonEmptyInput(scanner.nextLine(), "Case ID").toUpperCase();
        Case c = courtManager.searchCase(id);
        System.out.println("  Current: " + c);
        System.out.println("  1. Update Title / Priority  |  2. Mark Completed  |  3. Cancel Case  |  4. Delete Permanently");
        System.out.print(BC + "> Choose action (1-4): " + R);
        int action = parseIntInput(scanner.nextLine(), "Case action");
        switch (action) {
            case 1:
                System.out.print(BC + "> New Title (blank to keep current): " + R);
                String newTitle = scanner.nextLine().trim();
                System.out.print(BC + "> New Priority (1. High, 2. Medium, 3. Low, blank to keep): " + R);
                String priInput = scanner.nextLine().trim();
                Priority newPri = priInput.isEmpty() ? null : parsePriorityChoice(priInput);
                if (newTitle.isEmpty() && newPri == null) {
                    System.out.println(Y + "[INFO] No changes provided." + R);
                } else {
                    courtManager.updateCaseDetails(id, newTitle, newPri);
                    System.out.println(G + "[OK] Updated case " + id + "." + R);
                }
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
        int opt = parseIntInput(scanner.nextLine(), "Import/Export option");
        if (opt == 1) {
            courtManager.exportToCsv();
            System.out.println(G + "[OK] Exported judges.csv, courtrooms.csv, cases.csv, schedules.csv to data/." + R);
        } else if (opt == 2) {
            int count = courtManager.importFromCsv();
            System.out.println(count > 0
                    ? G + "[OK] Imported " + count + " record(s) from CSV." + R
                    : Y + "[INFO] No CSV files found in data/ to import." + R);
        } else if (opt == 3) {
            System.out.print(BC + "> Enter batch file path (e.g. data/batch_cases.txt): " + R);
            String path = requireNonEmptyInput(scanner.nextLine(), "Batch file path");
            int imported = courtManager.importCasesWithTokenizer(path);
            System.out.println(G + "[OK] StreamTokenizer imported " + imported + " case(s)." + R);
        } else {
            throw new IllegalArgumentException("Choose 1, 2, or 3.");
        }
    }

    // --- Input Validation Helpers ---

    private static String readNonEmpty(String prompt) {
        while (true) {
            System.out.print(BC + prompt + R);
            String val = scanner.nextLine().trim();
            if (!val.isEmpty()) return val;
            System.out.println(RD + "[WARN] Input cannot be empty. Please try again." + R);
        }
    }

    private static int readIntInRange(String prompt, int min, int max) {
        while (true) {
            System.out.print(BC + prompt + R);
            try {
                int val = Integer.parseInt(scanner.nextLine().trim());
                if (val >= min && val <= max) return val;
                System.out.printf(RD + "[WARN] Please enter a value between %d and %d.\n" + R, min, max);
            } catch (NumberFormatException e) {
                System.out.println(RD + "[WARN] Invalid number format. Please enter an integer." + R);
            }
        }
    }

    private static double readPositiveDouble(String prompt) {
        while (true) {
  
            System.out.print(BC + prompt + R);
            try {
                double val = Double.parseDouble(scanner.nextLine().trim());
                if (Double.isFinite(val) && val >= 0) return val;
                System.out.println(RD + "[WARN] Value must be a non-negative finite number." + R);
            } catch (NumberFormatException e) {
                System.out.println(RD + "[WARN] Invalid decimal value." + R);
            }
        }
    }

    private static boolean readYesNo(String prompt) {
        while (true) {
            System.out.print(BC + prompt + R);
            String ans = scanner.nextLine().trim().toUpperCase();
            if (ans.equals("Y") || ans.equals("YES")) return true;
            if (ans.equals("N") || ans.equals("NO")) return false;
            System.out.println(RD + "[WARN] Please enter Y or N." + R);
        }
    }
}
