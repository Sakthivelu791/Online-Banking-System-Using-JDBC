package banking;

import banking.model.Account;
import banking.service.BankingService;

import java.util.List;
import java.util.Scanner;

public class Main {

    private static final BankingService service = new BankingService();
    private static final Scanner        sc      = new Scanner(System.in);

    public static void main(String[] args) {
        boolean run = true;
        while (run) {
            printMenu();
            int choice = readInt("Choose: ");
            System.out.println();
            try {
                switch (choice) {
                    case 1 -> openAccount();
                    case 2 -> deposit();
                    case 3 -> withdraw();
                    case 4 -> transfer();
                    case 5 -> checkBalance();
                    case 6 -> history();
                    case 7 -> listAccounts();
                    case 8 -> deleteAccount();
                    case 0 -> { run = false; System.out.println("Goodbye!"); }
                    default -> System.out.println("Invalid option.");
                }
            } catch (Exception e) {
                System.out.println("ERROR: " + e.getMessage());
            }
            System.out.println();
        }
        sc.close();
    }

    private static void openAccount() {
        String name   = prompt("Holder name        : ");
        String type   = prompt("Type [SAVINGS/CURRENT/FIXED_DEPOSIT]: ").toUpperCase();
        double deposit = readDouble("Initial deposit (₹): ");
        Account a = service.createAccount(name, type, deposit);
        System.out.println("  Account Number : " + a.getAccountNumber());
        System.out.printf ("  Balance        : ₹%.2f%n", a.getBalance());
    }

    private static void deposit() {
        String number = prompt("Account number: ");
        double amount  = readDouble("Amount (₹)    : ");
        service.deposit(number, amount);
    }

    private static void withdraw() {
        String number = prompt("Account number: ");
        double amount  = readDouble("Amount (₹)    : ");
        service.withdraw(number, amount);
    }

    private static void transfer() {
        String from   = prompt("From account  : ");
        String to     = prompt("To account    : ");
        double amount  = readDouble("Amount (₹)    : ");
        service.transfer(from, to, amount);
    }

    private static void checkBalance() {
        service.checkBalance(prompt("Account number: "));
    }

    private static void history() {
        service.printTransactionHistory(prompt("Account number: "));
    }

    private static void listAccounts() {
        List<Account> list = service.listAllAccounts();
        if (list.isEmpty()) { System.out.println("No accounts found."); return; }
        System.out.printf("%-6s %-14s %-20s %-15s %10s%n",
                "ID", "Number", "Holder", "Type", "Balance");
        System.out.println("-".repeat(70));
        for (Account a : list)
            System.out.printf("%-6d %-14s %-20s %-15s %10.2f%n",
                    a.getAccountId(), a.getAccountNumber(),
                    a.getHolderName(), a.getAccountType(), a.getBalance());
    }

    private static void deleteAccount() {
        service.deleteAccount(readInt("Account ID to delete: "));
    }


    private static void printMenu() {
        System.out.println("────────────────────────────────────────");
        System.out.println(" 1. Open Account      5. Check Balance");
        System.out.println(" 2. Deposit           6. Transaction History");
        System.out.println(" 3. Withdraw          7. List All Accounts");
        System.out.println(" 4. Transfer          8. Delete Account");
        System.out.println("                      0. Exit");
        System.out.println("────────────────────────────────────────");
    }

    private static String prompt(String msg) { System.out.print(msg); return sc.nextLine().trim(); }

    private static int readInt(String msg) {
        System.out.print(msg);
        try { return Integer.parseInt(sc.nextLine().trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    private static double readDouble(String msg) {
        System.out.print(msg);
        try { return Double.parseDouble(sc.nextLine().trim()); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Invalid amount."); }
    }
}
