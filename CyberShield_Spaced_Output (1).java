import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/*
 * CyberShield - Java console prototype
 * Compile: javac CyberShield.java
 * Run:     java CyberShield
 *
 * Demo accounts:
 * Admin:        admin / Admin@123
 * Investigator: investigator / Invest@123
 *
 * Data is stored in cyber_shield_data.ser in the working directory.
 * Use fictional data only. This is an educational prototype, not an official
 * police reporting channel or a production evidence-management system.
 */
public class CyberShield {
    private static final Scanner IN = new Scanner(System.in);
    private static final String DATA_FILE = "cyber_shield_data.ser";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static Store store = loadStore();

    public static void main(String[] args) {
        seedDemoAccounts();
        saveStore();
        printSpaced("\n==============================================");
        printSpaced("       CYBERSHIELD - CYBERCRIME PORTAL");
        printSpaced(" Intelligent Complaint & Investigation Support");
        printSpaced("==============================================");
        while (true) {
            printSpaced("\n1. Citizen registration\n\n2. Citizen login\n\n3. Admin login\n\n4. Investigator login\n\n5. Exit");
            int choice = number("Choose: ", 1, 5);
            switch (choice) {
                case 1 -> registerCitizen();
                case 2 -> citizenLogin();
                case 3 -> adminLogin();
                case 4 -> investigatorLogin();
                case 5 -> { saveStore(); printSpaced("Thank you for using CyberShield."); return; }
            }
        }
    }

    // ---------------------------- Authentication ----------------------------

    private static void seedDemoAccounts() {
        store.users.putIfAbsent("admin", new User("admin", hash("Admin@123"), "ADMIN", "System Administrator"));
        store.users.putIfAbsent("investigator", new User("investigator", hash("Invest@123"), "INVESTIGATOR", "Demo Investigator"));
    }

    private static void registerCitizen() {
        printSpaced("\n--- Citizen Registration ---");
        String name = required("Full name: ");
        String username = required("Create username: ").toLowerCase(Locale.ROOT);
        if (store.users.containsKey(username)) {
            printSpaced("Username already exists.");
            return;
        }
        String password = required("Create password (minimum 8 characters): ");
        if (password.length() < 8) {
            printSpaced("Password must contain at least 8 characters.");
            return;
        }
        store.users.put(username, new User(username, hash(password), "CITIZEN", name));
        saveStore();
        printSpaced("Registration successful. You can now log in.");
    }

    private static User authenticate(String role) {
        String username = required("Username: ").toLowerCase(Locale.ROOT);
        String password = required("Password: ");
        User user = store.users.get(username);
        if (user == null || !user.role.equals(role) || !user.passwordHash.equals(hash(password))) {
            printSpaced("Invalid credentials or role.");
            return null;
        }
        printSpaced("Welcome, " + user.name + ".");
        return user;
    }

    private static void citizenLogin() {
        User user = authenticate("CITIZEN");
        if (user != null) citizenMenu(user);
    }

    private static void adminLogin() {
        User user = authenticate("ADMIN");
        if (user != null) adminMenu(user);
    }

    private static void investigatorLogin() {
        User user = authenticate("INVESTIGATOR");
        if (user != null) investigatorMenu(user);
    }

    // ------------------------------- Citizen --------------------------------

    private static void citizenMenu(User user) {
        while (true) {
            printSpaced("\n--- CITIZEN DASHBOARD ---");
            printSpaced("1. Register complaint\n\n2. View my complaints\n\n3. Track complaint\n\n4. Logout");
            int c = number("Choose: ", 1, 4);
            if (c == 1) createComplaint(user);
            else if (c == 2) listCitizenComplaints(user);
            else if (c == 3) trackComplaint(user, false);
            else return;
        }
    }

    private static void createComplaint(User user) {
        printSpaced("\n--- New Cybercrime Complaint ---");
        String[] categories = {"UPI / Payment Fraud", "Phishing", "Social Media Hacking",
                "Identity Theft", "Cyberbullying", "Online Shopping Fraud", "Email Fraud", "Banking Fraud"};
        for (int i = 0; i < categories.length; i++) printSpaced((i + 1) + ". " + categories[i]);
        String category = categories[number("Select category: ", 1, categories.length) - 1];
        String description = required("Describe what happened: ");
        double loss = decimal("Approximate financial loss (enter 0 if none): ", 0, 1_000_000_000);
        int victims = number("Number of known affected victims (1-10000): ", 1, 10000);
        String identifier = optional("Suspicious UPI ID / phone / email / website (optional): ");
        String transaction = optional("Transaction/reference ID (optional): ");
        String evidence = optional("Evidence file name/reference (do not upload private credentials): ");

        String id = String.format("CS-%06d", store.nextId++);
        Complaint cp = new Complaint(id, user.username, category, description, loss, victims,
                identifier, transaction, evidence);
        cp.addEvent("Complaint submitted by citizen");
        store.complaints.put(id, cp);
        saveStore();

        printSpaced("\nComplaint registered successfully.");
        printSpaced("Complaint ID : " + id);
        printSpaced("Status       : " + cp.status);
        printSpaced("Priority     : " + priorityLabel(priorityScore(cp)));
        List<String> duplicates = findPotentialDuplicates(cp);
        if (!duplicates.isEmpty()) {
            printSpaced("Notice: Similar existing complaint(s) flagged for human review: " + duplicates);
        }
        printSpaced("Keep your complaint ID to track progress.");
    }

    private static void listCitizenComplaints(User user) {
        boolean found = false;
        printSpaced("\n--- Your Complaints ---");
        for (Complaint c : store.complaints.values()) {
            if (c.owner.equals(user.username)) {
                printComplaintSummary(c);
                found = true;
            }
        }
        if (!found) printSpaced("No complaints registered yet.");
    }

    private static void trackComplaint(User user, boolean admin) {
        String id = required("Complaint ID: ").toUpperCase(Locale.ROOT);
        Complaint c = store.complaints.get(id);
        if (c == null || (!admin && !c.owner.equals(user.username))) {
            printSpaced("Complaint not found or you are not authorized to view it.");
            return;
        }
        printComplaint(c);
    }

    // -------------------------------- Admin ---------------------------------

    private static void adminMenu(User user) {
        while (true) {
            printSpaced("\n--- ADMIN DASHBOARD ---");
            printSpaced("1. View all complaints\n\n2. Assign investigator\n\n3. Update complaint status");
            printSpaced("4. Fraud pattern alerts\n\n5. Related complaint graph (BFS)");
            printSpaced("6. Priority queue\n7. Duplicate complaint review\n8. Cybercrime trend report\n9. Logout");
            int c = number("Choose: ", 1, 9);
            switch (c) {
                case 1 -> store.complaints.values().forEach(CyberShield::printComplaintSummary);
                case 2 -> assignInvestigator();
                case 3 -> updateStatus();
                case 4 -> fraudAlerts();
                case 5 -> graphSearch();
                case 6 -> showPriorityQueue();
                case 7 -> duplicateReview();
                case 8 -> trendReport();
                case 9 -> { return; }
            }
        }
    }

    private static void assignInvestigator() {
        String id = required("Complaint ID: ").toUpperCase(Locale.ROOT);
        Complaint c = store.complaints.get(id);
        if (c == null) { printSpaced("Complaint not found."); return; }
        List<User> investigators = usersByRole("INVESTIGATOR");
        if (investigators.isEmpty()) { printSpaced("No investigators registered."); return; }
        printSpaced("Available investigators:");
        for (User u : investigators) printSpaced("- " + u.username + " (" + u.name + ")");
        String username = required("Investigator username: ").toLowerCase(Locale.ROOT);
        if (store.users.containsKey(username) && store.users.get(username).role.equals("INVESTIGATOR")) {
            c.assignedTo = username;
            c.status = "ASSIGNED";
            c.addEvent("Assigned to investigator: " + username);
            saveStore();
            printSpaced("Investigator assigned.");
        } else printSpaced("Invalid investigator username.");
    }

    private static void updateStatus() {
        String id = required("Complaint ID: ").toUpperCase(Locale.ROOT);
        Complaint c = store.complaints.get(id);
        if (c == null) { printSpaced("Complaint not found."); return; }
        String[] statuses = {"UNDER REVIEW", "ASSIGNED", "INVESTIGATION IN PROGRESS", "RESOLVED", "CLOSED"};
        for (int i = 0; i < statuses.length; i++) printSpaced((i + 1) + ". " + statuses[i]);
        String next = statuses[number("New status: ", 1, statuses.length) - 1];
        c.status = next;
        c.addEvent("Status changed to " + next + " by administrator");
        saveStore();
        printSpaced("Status updated.");
    }

    private static void fraudAlerts() {
        Map<String, Set<String>> index = identifierIndex();
        boolean any = false;
        printSpaced("\n--- Repeated Identifier Alerts ---");
        for (Map.Entry<String, Set<String>> e : index.entrySet()) {
            if (e.getValue().size() > 1) {
                printSpaced("Identifier: " + e.getKey());
                printSpaced("Appears in : " + e.getValue());
                printSpaced("Flag       : POSSIBLE CONNECTION - VERIFY MANUALLY\n");
                any = true;
            }
        }
        if (!any) printSpaced("No repeated identifiers found in current records.");
    }

    private static void graphSearch() {
        String start = required("Starting complaint ID: ").toUpperCase(Locale.ROOT);
        if (!store.complaints.containsKey(start)) { printSpaced("Complaint not found."); return; }
        Map<String, Set<String>> graph = buildGraph();
        printSpaced("BFS related complaints: " + bfs(graph, start));
        printSpaced("DFS related complaints: " + dfs(graph, start));
        printSpaced("Connections are based on shared reported identifiers, not proof of wrongdoing.");
    }

    private static void showPriorityQueue() {
        PriorityQueue<Complaint> pq = new PriorityQueue<>(
                Comparator.comparingInt(CyberShield::priorityScore).reversed()
                        .thenComparing(c -> c.createdAt));
        for (Complaint c : store.complaints.values()) {
            if (!c.status.equals("RESOLVED") && !c.status.equals("CLOSED")) pq.add(c);
        }
        printSpaced("\n--- Open Complaints: Highest Priority First ---");
        if (pq.isEmpty()) printSpaced("No open complaints.");
        while (!pq.isEmpty()) {
            Complaint c = pq.poll();
            System.out.printf("%s | %-10s | score=%d | loss=%.2f | %s%n%n",
                    c.id, priorityLabel(priorityScore(c)), priorityScore(c), c.loss, c.category);
        }
    }

    private static void duplicateReview() {
        printSpaced("\n--- Potential Duplicate Matches ---");
        boolean any = false;
        List<Complaint> all = new ArrayList<>(store.complaints.values());
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                Complaint a = all.get(i), b = all.get(j);
                if (isPotentialDuplicate(a, b)) {
                    printSpaced(a.id + " <--> " + b.id + " | Review manually");
                    any = true;
                }
            }
        }
        if (!any) printSpaced("No potential duplicates detected.");
    }

    private static void trendReport() {
        Map<String, Integer> byCategory = new HashMap<>();
        double totalLoss = 0;
        int open = 0, resolved = 0;
        for (Complaint c : store.complaints.values()) {
            byCategory.merge(c.category, 1, Integer::sum);
            totalLoss += c.loss;
            if (c.status.equals("RESOLVED") || c.status.equals("CLOSED")) resolved++;
            else open++;
        }
        printSpaced("\n--- Cybercrime Trend Report ---");
        printSpaced("Total complaints       : " + store.complaints.size());
        System.out.printf("Total reported loss    : %.2f%n%n", totalLoss);
        printSpaced("Open complaints        : " + open);
        printSpaced("Resolved / closed      : " + resolved);
        printSpaced("Complaints by category :");
        byCategory.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
                .forEach(e -> printSpaced("  " + e.getKey() + " : " + e.getValue()));
    }

    // ----------------------------- Investigator -----------------------------

    private static void investigatorMenu(User user) {
    while (true) {
        printSpaced("\n--- INVESTIGATOR DASHBOARD ---");
        printSpaced("1. View assigned cases");
        printSpaced("2. View case details");
        printSpaced("3. Add investigation note");
        printSpaced("4. Update investigation progress");
        printSpaced("5. View related complaints");
        printSpaced("6. Evidence verification and findings");
        printSpaced("7. Logout");

        int c = number("Choose: ", 1, 7);

        switch (c) {
            case 1 -> {
                for (Complaint cp : store.complaints.values()) {
                    if (user.username.equals(cp.assignedTo)) {
                        printComplaintSummary(cp);
                    }
                }
            }
            case 2 -> investigatorView(user);
            case 3 -> addInvestigationNote(user);
            case 4 -> investigatorUpdate(user);
            case 5 -> investigatorRelated(user);
            case 6 -> evidenceInvestigation(user);
            case 7 -> { return; }
        }
    }
}

    private static Complaint assignedComplaint(User user) {
        String id = required("Complaint ID: ").toUpperCase(Locale.ROOT);
        Complaint c = store.complaints.get(id);
        if (c == null || !user.username.equals(c.assignedTo)) {
            printSpaced("Case not found or not assigned to you.");
            return null;
        }
        return c;
    }

    private static void investigatorView(User user) {
        Complaint c = assignedComplaint(user);
        if (c != null) printComplaint(c);
    }

    private static void addInvestigationNote(User user) {
        Complaint c = assignedComplaint(user);
        if (c == null) return;
        c.addEvent("Investigator note: " + required("Enter note: "));
        saveStore();
        printSpaced("Investigation timeline updated.");
    }

    private static void investigatorUpdate(User user) {
        Complaint c = assignedComplaint(user);
        if (c == null) return;
        String[] statuses = {"INVESTIGATION IN PROGRESS", "RESOLVED"};
        for (int i = 0; i < statuses.length; i++) printSpaced((i + 1) + ". " + statuses[i]);
        String next = statuses[number("Select progress: ", 1, statuses.length) - 1];
        c.status = next;
        c.addEvent("Investigator updated status to " + next);
        saveStore();
        printSpaced("Progress updated.");
    }

    private static void investigatorRelated(User user) {
        Complaint c = assignedComplaint(user);
        if (c == null) return;
        printSpaced("Related complaints: " + bfs(buildGraph(), c.id));
    }
    private static void evidenceInvestigation(User user) {

    Complaint c = assignedComplaint(user);
    if (c == null) return;

    printSpaced("\n--- EVIDENCE VERIFICATION ---");
    printSpaced("Complaint ID: " + c.id);

    printSpaced("\n1. Payment proof");
    printSpaced("2. Order confirmation");
    printSpaced("3. Seller details");
    printSpaced("4. Delivery status");

    String[] evidenceTypes = {
        "Payment proof",
        "Order confirmation",
        "Seller details",
        "Delivery status"
    };

    for (String type : evidenceTypes) {

        printSpaced("\n" + type);
        printSpaced("1. Verified");
        printSpaced("2. Pending verification");
        printSpaced("3. Not provided");

        int choice = number("Select status: ", 1, 3);

        String result;

        if (choice == 1) {
            result = "Verified";
        } else if (choice == 2) {
            result = "Pending verification";
        } else {
            result = "Not provided";
        }

        c.addEvent(type + " : " + result);
    }

    String findings = required(
        "\nEnter investigation findings: "
    );

    String nextAction = required(
        "Enter next investigation action: "
    );

    c.addEvent("Investigation findings: " + findings);
    c.addEvent("Next action: " + nextAction);

    saveStore();

    printSpaced("\nInvestigation report saved successfully!");
}

    // ------------------------------ DSA engine -------------------------------

    private static Map<String, Set<String>> identifierIndex() {
        Map<String, Set<String>> index = new HashMap<>();
        for (Complaint c : store.complaints.values()) {
            for (String token : identifiers(c)) {
                index.computeIfAbsent(token, k -> new HashSet<>()).add(c.id);
            }
        }
        return index;
    }

    private static List<String> identifiers(Complaint c) {
        List<String> result = new ArrayList<>();
        if (!c.suspiciousIdentifier.isBlank()) result.add(normalize(c.suspiciousIdentifier));
        if (!c.transactionRef.isBlank()) result.add(normalize(c.transactionRef));
        return result;
    }

    private static Map<String, Set<String>> buildGraph() {
        Map<String, Set<String>> graph = new HashMap<>();
        for (String id : store.complaints.keySet()) graph.put(id, new TreeSet<>());
        for (Set<String> group : identifierIndex().values()) {
            List<String> ids = new ArrayList<>(group);
            for (int i = 0; i < ids.size(); i++)
                for (int j = i + 1; j < ids.size(); j++) {
                    graph.get(ids.get(i)).add(ids.get(j));
                    graph.get(ids.get(j)).add(ids.get(i));
                }
        }
        return graph;
    }

    private static List<String> bfs(Map<String, Set<String>> graph, String start) {
        List<String> order = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Queue<String> q = new ArrayDeque<>();
        q.add(start); visited.add(start);
        while (!q.isEmpty()) {
            String current = q.poll(); order.add(current);
            for (String next : graph.getOrDefault(current, Set.of()))
                if (visited.add(next)) q.add(next);
        }
        return order;
    }

    private static List<String> dfs(Map<String, Set<String>> graph, String start) {
        List<String> order = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (!visited.add(current)) continue;
            order.add(current);
            List<String> neighbors = new ArrayList<>(graph.getOrDefault(current, Set.of()));
            Collections.reverse(neighbors);
            for (String next : neighbors) if (!visited.contains(next)) stack.push(next);
        }
        return order;
    }

    private static List<String> findPotentialDuplicates(Complaint candidate) {
        List<String> matches = new ArrayList<>();
        for (Complaint other : store.complaints.values()) {
            if (!other.id.equals(candidate.id) && isPotentialDuplicate(candidate, other)) matches.add(other.id);
        }
        return matches;
    }

    private static boolean isPotentialDuplicate(Complaint a, Complaint b) {
        if (!a.transactionRef.isBlank() && normalize(a.transactionRef).equals(normalize(b.transactionRef))) return true;
        if (!a.suspiciousIdentifier.isBlank()
                && normalize(a.suspiciousIdentifier).equals(normalize(b.suspiciousIdentifier))) return true;
        return similarity(a.description, b.description) >= 0.78;
    }

    // Jaccard similarity over lowercase word sets; a simple review flag, not a verdict.
    private static double similarity(String a, String b) {
        Set<String> x = words(a), y = words(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> intersection = new HashSet<>(x); intersection.retainAll(y);
        Set<String> union = new HashSet<>(x); union.addAll(y);
        return (double) intersection.size() / union.size();
    }

    private static Set<String> words(String s) {
        Set<String> set = new HashSet<>();
        for (String w : s.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
            if (w.length() > 2) set.add(w);
        return set;
    }

    private static int priorityScore(Complaint c) {
        int score = 0;
        if (c.loss >= 100000) score += 50;
        else if (c.loss >= 25000) score += 35;
        else if (c.loss > 0) score += 20;
        score += Math.min(c.victims, 10) * 3;
        String cat = c.category.toLowerCase(Locale.ROOT);
        if (cat.contains("banking") || cat.contains("upi") || cat.contains("payment")) score += 20;
        else if (cat.contains("identity") || cat.contains("hacking")) score += 15;
        else score += 10;
        if (c.status.equals("SUBMITTED") || c.status.equals("UNDER REVIEW")) score += 5;
        return score;
    }

    private static String priorityLabel(int score) {
        if (score >= 75) return "HIGH";
        if (score >= 45) return "MEDIUM";
        return "NORMAL";
    }

    // Prints one output line followed by a blank line for clearer spacing.
    private static void printSpaced(String message) {
        System.out.println(message);
        System.out.println();
    }

    // ------------------------------- Utilities -------------------------------

    private static List<User> usersByRole(String role) {
        List<User> result = new ArrayList<>();
        for (User u : store.users.values()) if (u.role.equals(role)) result.add(u);
        return result;
    }

    private static void printComplaintSummary(Complaint c) {
        System.out.printf("%s | %-28s | %-25s | %-10s | %s%n%n",
                c.id, c.category, c.status, priorityLabel(priorityScore(c)), c.owner);
    }

    private static void printComplaint(Complaint c) {
        printSpaced("\nComplaint ID : " + c.id);
        printSpaced("Citizen      : " + c.owner);
        printSpaced("Category     : " + c.category);
        printSpaced("Description  : " + c.description);
        System.out.printf("Reported loss: %.2f%n%n", c.loss);
        printSpaced("Victims      : " + c.victims);
        printSpaced("Identifier   : " + (c.suspiciousIdentifier.isBlank() ? "Not provided" : c.suspiciousIdentifier));
        printSpaced("Transaction  : " + (c.transactionRef.isBlank() ? "Not provided" : c.transactionRef));
        printSpaced("Evidence ref : " + (c.evidenceRef.isBlank() ? "Not provided" : c.evidenceRef));
        printSpaced("Assigned to  : " + (c.assignedTo.isBlank() ? "Not assigned" : c.assignedTo));
        printSpaced("Status       : " + c.status);
        printSpaced("Priority     : " + priorityLabel(priorityScore(c)));
        printSpaced("--- Investigation Timeline ---");
        c.timeline.forEach(CyberShield::printSpaced);
    }

    private static String required(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = IN.nextLine().trim();
            if (!s.isEmpty()) return s;
            printSpaced("This field cannot be empty.");
        }
    }

    private static String optional(String prompt) {
        System.out.print(prompt);
        return IN.nextLine().trim();
    }

    private static int number(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int n = Integer.parseInt(IN.nextLine().trim());
                if (n >= min && n <= max) return n;
            } catch (NumberFormatException ignored) { }
            printSpaced("Enter a whole number from " + min + " to " + max + ".");
        }
    }

    private static double decimal(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            try {
                double n = Double.parseDouble(IN.nextLine().trim());
                if (Double.isFinite(n) && n >= min && n <= max) return n;
            } catch (NumberFormatException ignored) { }
            printSpaced("Enter a valid amount from " + min + " to " + max + ".");
        }
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }

    private static String hash(String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(password.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Password hashing unavailable", e);
        }
    }

    private static Store loadStore() {
        File f = new File(DATA_FILE);
        if (!f.exists()) return new Store();
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f))) {
            return (Store) in.readObject();
        } catch (Exception e) {
            printSpaced("Could not read saved data; starting with an empty store.");
            return new Store();
        }
    }

    private static void saveStore() {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
            out.writeObject(store);
        } catch (IOException e) {
            printSpaced("Warning: data could not be saved: " + e.getMessage());
        }
    }

    // -------------------------------- Models --------------------------------

    private static class Store implements Serializable {
        private static final long serialVersionUID = 1L;
        Map<String, User> users = new LinkedHashMap<>();
        Map<String, Complaint> complaints = new LinkedHashMap<>();
        int nextId = 1;
    }

    private static class User implements Serializable {
        private static final long serialVersionUID = 1L;
        String username, passwordHash, role, name;
        User(String username, String passwordHash, String role, String name) {
            this.username = username; this.passwordHash = passwordHash; this.role = role; this.name = name;
        }
    }

    private static class Complaint implements Serializable {
        private static final long serialVersionUID = 1L;
        String id, owner, category, description, suspiciousIdentifier, transactionRef, evidenceRef;
        String status = "SUBMITTED", assignedTo = "";
        double loss;
        int victims;
        String createdAt;
        List<String> timeline = new ArrayList<>();

        Complaint(String id, String owner, String category, String description, double loss, int victims,
                  String suspiciousIdentifier, String transactionRef, String evidenceRef) {
            this.id = id; this.owner = owner; this.category = category; this.description = description;
            this.loss = loss; this.victims = victims; this.suspiciousIdentifier = suspiciousIdentifier;
            this.transactionRef = transactionRef; this.evidenceRef = evidenceRef;
            this.createdAt = LocalDateTime.now().format(TIME);
        }

        void addEvent(String event) {
            timeline.add(LocalDateTime.now().format(TIME) + " - " + event);
        }
    }
}