import java.util.TreeMap;

final class Bank {
    private final TreeMap<Integer, Account> accounts = new TreeMap<>();
    private final TransactionLog log;

    Bank(TransactionLog log) {
        this.log = log;
    }

    synchronized void createAccount(int id, long initialBalance) {
        if (initialBalance < 0) {
            throw new IllegalArgumentException("Начальный баланс не может быть отрицательным");
        }
        if (accounts.putIfAbsent(id, new Account(id, initialBalance)) != null) {
            throw new IllegalArgumentException("Счёт уже существует: " + id);
        }
        log.record(TransactionLog.Operation.OPEN, null, id, initialBalance, true);
    }

    void deposit(int id, long amount) {
        requirePositive(amount);
        Account account = findAccount(id);
        account.lock.lock();
        try {
            account.balance = Math.addExact(account.balance, amount);
            log.record(TransactionLog.Operation.DEPOSIT, null, id, amount, true);
        } finally {
            account.lock.unlock();
        }
    }

    boolean withdraw(int id, long amount) {
        requirePositive(amount);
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

    boolean transfer(int fromId, int toId, long amount) {
        requirePositive(amount);
        if (fromId == toId) {
            throw new IllegalArgumentException("Нужны два разных счёта");
        }

        Account from = findAccount(fromId);
        Account to = findAccount(toId);
        Account first = from.id < to.id ? from : to;
        Account second = first == from ? to : from;

        first.lock.lock();
        second.lock.lock();
        try {
            boolean accepted = from.balance >= amount;
            if (accepted) {
                long newBalance = Math.addExact(to.balance, amount);
                from.balance -= amount;
                to.balance = newBalance;
            }
            log.record(TransactionLog.Operation.TRANSFER, fromId, toId, amount, accepted);
            return accepted;
        } finally {
            second.lock.unlock();
            first.lock.unlock();
        }
    }

    long balance(int id) {
        Account account = findAccount(id);
        account.lock.lock();
        try {
            return account.balance;
        } finally {
            account.lock.unlock();
        }
    }

    synchronized long totalBalance() {
        for (Account account : accounts.values()) {
            account.lock.lock();
        }
        try {
            long total = 0;
            for (Account account : accounts.values()) {
                total = Math.addExact(total, account.balance);
            }
            return total;
        } finally {
            for (Account account : accounts.descendingMap().values()) {
                account.lock.unlock();
            }
        }
    }

    private synchronized Account findAccount(int id) {
        Account account = accounts.get(id);
        if (account == null) {
            throw new IllegalArgumentException("Счёт не найден: " + id);
        }
        return account;
    }

    private static void requirePositive(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма операции должна быть положительной");
        }
    }
}
