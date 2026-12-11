import java.util.concurrent.locks.ReentrantLock;

public class Account {
    int id;
    ReentrantLock lock = new ReentrantLock();
    long balance;

    public Account(int id, long initialBalance) {
        this.id = id;
        this.balance = initialBalance;
    }
}