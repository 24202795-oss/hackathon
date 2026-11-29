package hackathon;

import java.util.Scanner;

/**
 * Displays all menus and processes user selections.
 * The only class that talks to the user through the console.
 *
 * Flow (plan section 5):
 *   login  ->  main menu  ->  submenus  ->  save & exit
 *
 * @author USER
 */
public class Menu {

    private Scanner input;
    private FinanceManager fm;
    private FileManager fileMgr;
    private ReportGenerator reports;
    private AHelper ahelper;       // the AI advisor
    private UserStore userStore;   // all registered accounts
    private User currentUser;      // the user who is logged in

    // Constructor: receives the shared objects and builds a ReportGenerator
    public Menu(FinanceManager fm, FileManager fileMgr, UserStore userStore) {
        this.input = new Scanner(System.in);
        this.fm = fm;
        this.fileMgr = fileMgr;
        this.userStore = userStore;
        this.reports = new ReportGenerator(fm);
        this.ahelper = new AHelper(fm);
        this.currentUser = null;
    }

    // ===== Helper: read a number safely (non-numeric input is rejected) =====

    private int readInt(String prompt) {
        System.out.print(prompt);
        while (!input.hasNextInt()) {
            System.out.println("Please enter a number!");
            input.next(); // throw away the invalid text
            System.out.print(prompt);
        }
        int value = input.nextInt();
        input.nextLine(); // consume the leftover newline
        return value;
    }

    // Same idea for money amounts: must be a positive number
    private double readDouble(String prompt) {
        System.out.print(prompt);
        while (!input.hasNextDouble()) {
            System.out.println("Please enter a valid amount!");
            input.next();
            System.out.print(prompt);
        }
        double value = input.nextDouble();
        input.nextLine();
        return value;
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        return input.nextLine();
    }

    // ===== LOGIN / REGISTER (accounts live in users.txt) =====

    public User login() {
        System.out.println("===== PERSONAL FINANCE SYSTEM =====");
        while (currentUser == null) {
            System.out.println("\n1. Login");
            System.out.println("2. Register new account");
            System.out.println("3. Exit");
            int choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1:
                    doLogin();
                    break;
                case 2:
                    doRegister();
                    break;
                case 3:
                    System.out.println("Goodbye!");
                    System.exit(0);
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        }
        System.out.println("Welcome, " + currentUser.getFullName() + "!");
        // All records created from now on belong to this user
        fm.setCurrentOwner(currentUser.getUsername());
        return currentUser;
    }

    private void doLogin() {
        String username = readLine("Username: ");
        String password = readLine("Password: ");

        User user = userStore.findUser(username);
        if (user != null && user.login(password)) {
            currentUser = user;
        } else {
            System.out.println("Wrong username or password.\n");
        }
    }

    private void doRegister() {
        System.out.println("\n--- NEW ACCOUNT ---");
        String username = readLine("Choose a username: ");
        String password = readLine("Choose a password: ");
        String fullName = readLine("Your full name: ");
        String role = readLine("Account type - type 'admin' for admin, "
                + "anything else for normal user: ");

        try {
            userStore.registerChecked(
                    username, password, fullName, role.equalsIgnoreCase("admin"));
            System.out.println("Account created! You can log in now.");
        } catch (DuplicateUsernameException e) {
            System.out.println("Could not create account: " + e.getMessage());
        }
    }

    // ===== MAIN MENU (plan section 8) =====

    public void run() {
        int choice;
        do {
            System.out.println("\n===== MAIN MENU =====");
            System.out.println("1. Dashboard");
            System.out.println("2. Income Management");
            System.out.println("3. Expense Management");
            System.out.println("4. Budget Management");
            System.out.println("5. Savings Goals");
            System.out.println("6. Ask AHelper (AI Advisor)");
            System.out.println("7. Financial Reports");
            System.out.println("8. Admin Menu (categories & users)");
            System.out.println("9. Save Data");
            System.out.println("10. Exit");

            choice = readInt("Enter your choice: ");

            switch (choice) {
                case 1:
                    showDashboard();
                    break;
                case 2:
                    incomeMenu();
                    break;
                case 3:
                    expenseMenu();
                    break;
                case 4:
                    budgetMenu();
                    break;
                case 5:
                    savingsMenu();
                    break;
                case 6:
                    ahelperMenu();
                    break;
                case 7:
                    reportsMenu();
                    break;
                case 8:
                    adminMenu();
                    break;
                case 9:
                    fileMgr.saveAll(fm);
                    System.out.println("Data saved!");
                    break;
                case 10:
                    fileMgr.saveAll(fm);
                    System.out.println("Data saved. Thank you, "
                            + currentUser.getFullName() + "!");
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 10);
    }

    // ===== AHELPER submenu (the AI advisor, spec section 3) =====

    private void ahelperMenu() {
        int choice;
        do {
            System.out.println("\n===== AHELPER - AI FINANCIAL ADVISOR =====");
            System.out.println("1. Analyse My Spending");
            System.out.println("2. Predict My Budget Status");
            System.out.println("3. Suggest Savings");
            System.out.println("4. Give Me Personalised Tips");
            System.out.println("5. Ask AHelper (quick questions)");
            System.out.println("6. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    ahelper.analyzeSpending();
                    break;
                case 2:
                    ahelper.predictBudgetStatus();
                    break;
                case 3:
                    ahelper.suggestSavings();
                    break;
                case 4:
                    ahelper.giveTips();
                    break;
                case 5:
                    ahelper.chat(input);
                    break;
                case 6:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 6);
    }

    // ===== Dashboard: quick overview (plan section 8, option 1) =====

    private void showDashboard() {
        System.out.println("\n===== DASHBOARD =====");
        System.out.println("Balance: RM" + fm.getBalance());
        System.out.println("Total income: RM" + fm.getTotalIncome()
                + " | Total expenses: RM" + fm.getTotalExpenses());

        // Budget warnings on the dashboard
        for (int i = 0; i < fm.getMyBudgetCount(); i++) {
            Budget b = fm.getMyBudgets()[i];
            String status = b.getStatus();
            if (!status.equals("Under control")) {
                System.out.println("ALERT - " + b.getCategory() + ": " + status);
            }
        }
    }

    // ===== INCOME submenu (admin sees the menu but cannot edit) =====

    private void incomeMenu() {
        int choice;
        do {
            System.out.println("\n===== INCOME MANAGEMENT =====");
            System.out.println("1. Add Income");
            System.out.println("2. View All Income");
            System.out.println("3. Search Income");
            System.out.println("4. Update Income");
            System.out.println("5. Delete Income");
            System.out.println("6. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    if (!isNormalUser()) break;
                    String date = readLine("Date (dd/mm/yyyy): ");
                    String desc = readLine("Description: ");
                    double amount = readDouble("Amount (RM): ");
                    String source = readLine("Source: ");
                    Income income = new Income(fm.getCurrentOwner(), date, desc, amount, source);
                    try {
                        fm.addIncomeChecked(income);
                        System.out.println("Income recorded!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot add income: " + e.getMessage());
                    }
                    break;
                case 2:
                    System.out.println("\n--- ALL INCOME ---");
                    for (int i = 0; i < fm.getMyIncomeCount(); i++) {
                        System.out.println((i + 1) + ".");
                        fm.getMyIncomes()[i].displayDetails();
                    }
                    if (fm.getMyIncomeCount() == 0) {
                        System.out.println("(no income recorded)");
                    }
                    break;
                case 3:
                    String src = readLine("Search source: ");
                    Income found = fm.searchIncomeBySource(src);
                    if (found != null) {
                        found.displayDetails();
                    } else {
                        System.out.println("No income from that source.");
                    }
                    break;
                case 4:
                    if (!isNormalUser()) break;
                    String srcU = readLine("Source to update: ");
                    double newAmt = readDouble("New amount (RM): ");
                    try {
                        fm.updateIncomeAmountChecked(srcU, newAmt);
                        System.out.println("Income updated!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot update: " + e.getMessage());
                    } catch (RecordNotFoundException e) {
                        System.out.println("Cannot update: " + e.getMessage());
                    }
                    break;
                case 5:
                    if (!isNormalUser()) break;
                    int pos = readInt("Income number to delete: ") - 1;
                    try {
                        fm.deleteIncomeChecked(pos);
                        System.out.println("Income deleted.");
                    } catch (RecordNotFoundException e) {
                        System.out.println("Cannot delete: " + e.getMessage());
                    }
                    break;
                case 6:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 6);
    }

    // ===== EXPENSE submenu =====

    private void expenseMenu() {
        int choice;
        do {
            System.out.println("\n===== EXPENSE MANAGEMENT =====");
            System.out.println("1. Add Expense");
            System.out.println("2. View All Expenses");
            System.out.println("3. Search Expense");
            System.out.println("4. Update Expense");
            System.out.println("5. Delete Expense");
            System.out.println("6. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    if (!isNormalUser()) break;
                    String date = readLine("Date (dd/mm/yyyy): ");
                    String desc = readLine("Description: ");
                    double amount = readDouble("Amount (RM): ");
                    String category = readLine("Category (must exist): ");
                    Expense expense = new Expense(fm.getCurrentOwner(), date, desc, amount, category);
                    try {
                        fm.addExpenseChecked(expense);
                        System.out.println("Expense recorded!");
                        // Budget alert (plan section 9.4: alert at 100%)
                        Budget b = fm.findBudget(category);
                        if (b != null && b.getUsagePercent() >= 100) {
                            System.out.println("WARNING: " + category
                                    + " budget exceeded! " + b.getStatus());
                        } else if (b != null && b.getUsagePercent() >= 80) {
                            System.out.println("Heads up: you have used "
                                    + String.format("%.1f", b.getUsagePercent())
                                    + "% of your " + category + " budget.");
                        }
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot add expense: " + e.getMessage());
                    } catch (CategoryNotFoundException e) {
                        System.out.println("Cannot add expense: " + e.getMessage()
                                + " Ask an Admin to add categories.");
                    }
                    break;
                case 2:
                    System.out.println("\n--- ALL EXPENSES ---");
                    for (int i = 0; i < fm.getMyExpenseCount(); i++) {
                        System.out.println((i + 1) + ".");
                        fm.getMyExpenses()[i].displayDetails();
                    }
                    if (fm.getMyExpenseCount() == 0) {
                        System.out.println("(no expenses recorded)");
                    }
                    break;
                case 3:
                    String kw = readLine("Search keyword: ");
                    Expense found = fm.searchExpenseByDescription(kw);
                    if (found != null) {
                        found.displayDetails();
                    } else {
                        System.out.println("No expense matches that keyword.");
                    }
                    break;
                case 4:
                    if (!isNormalUser()) break;
                    int posU = readInt("Expense number to update: ") - 1;
                    double newAmt = readDouble("New amount (RM): ");
                    try {
                        fm.updateExpenseAmountChecked(posU, newAmt);
                        System.out.println("Expense updated!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot update: " + e.getMessage());
                    } catch (RecordNotFoundException e) {
                        System.out.println("Cannot update: " + e.getMessage());
                    }
                    break;
                case 5:
                    if (!isNormalUser()) break;
                    int posD = readInt("Expense number to delete: ") - 1;
                    try {
                        fm.deleteExpenseChecked(posD);
                        System.out.println("Expense deleted.");
                    } catch (RecordNotFoundException e) {
                        System.out.println("Cannot delete: " + e.getMessage());
                    }
                    break;
                case 6:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 6);
    }

    // ===== BUDGET submenu =====

    private void budgetMenu() {
        int choice;
        do {
            System.out.println("\n===== BUDGET MANAGEMENT =====");
            System.out.println("1. Set Monthly Budget");
            System.out.println("2. View Budgets");
            System.out.println("3. Check Budget Status");
            System.out.println("4. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    if (!isNormalUser()) break;
                    String cat = readLine("Category: ");
                    double limit = readDouble("Monthly limit (RM): ");
                    try {
                        fm.setBudgetChecked(cat, limit);
                        System.out.println("Budget saved!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot set budget: " + e.getMessage());
                    } catch (CategoryNotFoundException e) {
                        System.out.println("Cannot set budget: " + e.getMessage()
                                + " Ask an Admin to add categories.");
                    }
                    break;
                case 2:
                    System.out.println("\n--- ALL BUDGETS ---");
                    for (int i = 0; i < fm.getMyBudgetCount(); i++) {
                        fm.getMyBudgets()[i].displayDetails();
                        System.out.println();
                    }
                    if (fm.getMyBudgetCount() == 0) {
                        System.out.println("(no budgets set)");
                    }
                    break;
                case 3:
                    String catS = readLine("Category to check: ");
                    Budget b = fm.findBudget(catS);
                    if (b != null) {
                        b.displayDetails();
                    } else {
                        System.out.println("No budget set for that category.");
                    }
                    break;
                case 4:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 4);
    }

    // ===== SAVINGS submenu =====

    private void savingsMenu() {
        int choice;
        do {
            System.out.println("\n===== SAVINGS GOALS =====");
            System.out.println("1. Create Savings Goal");
            System.out.println("2. View Savings Goals");
            System.out.println("3. Add Savings");
            System.out.println("4. Check Progress");
            System.out.println("5. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    if (!isNormalUser()) break;
                    String name = readLine("Goal name: ");
                    double target = readDouble("Target amount (RM): ");
                    try {
                        fm.addGoalChecked(new SavingsGoal(fm.getCurrentOwner(), name, target));
                        System.out.println("Goal created!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot create goal: " + e.getMessage());
                    }
                    break;
                case 2:
                    System.out.println("\n--- ALL GOALS ---");
                    for (int i = 0; i < fm.getMyGoalCount(); i++) {
                        fm.getMyGoals()[i].displayDetails();
                        System.out.println();
                    }
                    if (fm.getMyGoalCount() == 0) {
                        System.out.println("(no savings goals yet)");
                    }
                    break;
                case 3:
                    String gName = readLine("Goal name: ");
                    double amt = readDouble("Amount to save (RM): ");
                    try {
                        fm.addToGoalChecked(gName, amt);
                        System.out.println("Savings added!");
                    } catch (InvalidAmountException e) {
                        System.out.println("Cannot add savings: " + e.getMessage());
                    } catch (RecordNotFoundException e) {
                        System.out.println("Cannot add savings: " + e.getMessage());
                    }
                    break;
                case 4:
                    String gCheck = readLine("Goal name: ");
                    SavingsGoal g = fm.findGoal(gCheck);
                    if (g != null) {
                        g.displayDetails();
                    } else {
                        System.out.println("Goal not found.");
                    }
                    break;
                case 5:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 5);
    }

    // ===== REPORTS submenu =====

    private void reportsMenu() {
        int choice;
        do {
            System.out.println("\n===== FINANCIAL REPORTS =====");
            System.out.println("1. Totals and Balance");
            System.out.println("2. Expense Breakdown by Category");
            System.out.println("3. Monthly Summary");
            System.out.println("4. Save Report to File");
            System.out.println("5. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    reports.showTotals();
                    break;
                case 2:
                    reports.showExpenseBreakdown();
                    break;
                case 3:
                    reports.showMonthlySummary();
                    break;
                case 4:
                    reports.saveReportToFile();
                    break;
                case 5:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 5);
    }

    // ===== ADMIN MENU (plan section 11: categories & users) =====

    private void adminMenu() {
        // Only admins may enter (uses the Admin class's own abilities)
        if (!(currentUser instanceof Admin)) {
            System.out.println("Admins only.");
            return;
        }
        Admin admin = (Admin) currentUser;   // now we can use Admin methods

        int choice;
        do {
            System.out.println("\n===== ADMIN MENU =====");
            System.out.println("1. Add Expense Category");
            System.out.println("2. View Expense Categories");
            System.out.println("3. View Registered Users");
            System.out.println("4. Register New User");
            System.out.println("5. Back to Main Menu");

            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    String name = readLine("New category name: ");
                    try {
                        fm.addCategoryChecked(name);
                        System.out.println("Category added!");
                    } catch (DuplicateCategoryException e) {
                        System.out.println("Cannot add category: " + e.getMessage());
                    }
                    break;
                case 2:
                    fmCategoryList();
                    break;
                case 3:
                    userStore.displayAll();
                    break;
                case 4:
                    doRegister();
                    break;
                case 5:
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        } while (choice != 5);
    }

    private void fmCategoryList() {
        System.out.println("\n--- EXPENSE CATEGORIES ---");
        for (int i = 0; i < fm.getCategoryCount(); i++) {
            System.out.println("  " + (i + 1) + ". "
                    + fm.getCategories()[i].getName());
        }
        if (fm.getCategoryCount() == 0) {
            System.out.println("(no categories yet)");
        }
    }

    // ===== Role check (plan section 11: admin cannot edit records) =====

    private boolean isNormalUser() {
        if (currentUser instanceof Admin) {
            System.out.println("Admins can only manage categories. "
                    + "This action is for normal users.");
            return false;
        }
        return true;
    }
}
