package banking.model;

public class Account {
    private int    accountId;
    private String accountNumber;
    private String holderName;
    private String accountType;
    private double balance;

    public Account() {}

    public Account(int id, String number, String holder, String type, double balance) {
        this.accountId     = id;
        this.accountNumber = number;
        this.holderName    = holder;
        this.accountType   = type;
        this.balance       = balance;
    }

    public int    getAccountId()     { return accountId; }
    public void   setAccountId(int id)   { this.accountId = id; }
    public String getAccountNumber() { return accountNumber; }
    public void   setAccountNumber(String n) { this.accountNumber = n; }
    public String getHolderName()    { return holderName; }
    public void   setHolderName(String n)    { this.holderName = n; }
    public String getAccountType()   { return accountType; }
    public void   setAccountType(String t)   { this.accountType = t; }
    public double getBalance()       { return balance; }
    public void   setBalance(double b)       { this.balance = b; }

    @Override
    public String toString() {
        return String.format("[%d] %s | %s | %s | ₹%.2f",
                accountId, accountNumber, holderName, accountType, balance);
    }
}
