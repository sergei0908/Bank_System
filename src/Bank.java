import java.util.TreeMap;

public class Bank {
    private final TreeMap<Integer, Account> accounts = new TreeMap<>();
    private final TransactionLog log;

    public Bank(TransactionLog log) {
        this.log = log;
    }

    public synchronized void createAccount(int id, long initialBalance) {
        if (initialBalance < 0) {
            throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
        }
        if (accounts.containsKey(id)) {
            throw new IllegalArgumentException("Счет уже существует: " + id);
        }
        accounts.put(id, new Account(id, initialBalance));
        log.record(TransactionLog.Operation.OPEN, null, id, initialBalance, true);
    }

    public void deposit(int id, long amount) {
        checkAmount(amount);
        Account account = findAccount(id);
        account.lock.lock();
        try {
            account.balance += amount;
            log.record(TransactionLog.Operation.DEPOSIT, null, id, amount, true);
        } finally {
            account.lock.unlock();
        }
    }

    public boolean withdraw(int id, long amount) {
        checkAmount(amount);
        Account account = findAccount(id);
        account.lock.lock();
        try {
            boolean accepted = account.balance >= amount;
            if (accepted) {
                account.balance -= amount;
            }
            log.record(TransactionLog.Operation.WITHDRAW, id, null, amount, accepted);
            return accepted;
        } finally {
            account.lock.unlock();
        }
    }

    public boolean transfer(int fromId, int toId, long amount) {
        checkAmount(amount);
        if (fromId == toId) {
            throw new IllegalArgumentException("Нужны два разных счета");
        }

        Account from = findAccount(fromId);
        Account to = findAccount(toId);
        Account first;
        Account second;
        if (from.id < to.id) {
            first = from;
            second = to;
        } else {
            first = to;
            second = from;
        }

        first.lock.lock();
        second.lock.lock();
        try {
            boolean accepted = from.balance >= amount;
            if (accepted) {
                from.balance -= amount;
                to.balance += amount;
            }
            log.record(TransactionLog.Operation.TRANSFER, fromId, toId, amount, accepted);
            return accepted;
        } finally {
            second.lock.unlock();
            first.lock.unlock();
        }
    }

    public long balance(int id) {
        Account account = findAccount(id);
        account.lock.lock();
        try {
            return account.balance;
        } finally {
            account.lock.unlock();
        }
    }

    public synchronized long totalBalance() {
        for (Account account : accounts.values()) {
            account.lock.lock();
        }
        try {
            long total = 0;
            for (Account account : accounts.values()) {
                total += account.balance;
            }
            return total;
        } finally {
            for (Account account : accounts.values()) {
                account.lock.unlock();
            }
        }
    }

    private synchronized Account findAccount(int id) {
        Account account = accounts.get(id);
        if (account == null) {
            throw new IllegalArgumentException("Счет не найден: " + id);
        }
        return account;
    }

    private static void checkAmount(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма операции должна быть положительной");
        }
    }
}