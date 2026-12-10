import java.util.concurrent.locks.ReentrantLock;

final class Account {
    final int id;
    final ReentrantLock lock = new ReentrantLock();
    long balance;

    Account(int id, long initialBalance) {
        this.id = id;
        this.balance = initialBalance;
    }
}
