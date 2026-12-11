import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

public class Main {
    private static final int ACCOUNT_COUNT = 20;
    private static final long INITIAL_BALANCE = 10_000;
    private static final int WORKER_COUNT = 8;
    private static final int TRANSFERS_PER_WORKER = 2_500;
    private static final long MAX_TRANSFER = 5_000;

    public static void main(String[] args) throws Exception {
        TransactionLog log = new TransactionLog();
        Bank bank = new Bank(log);

        for (int id = 1; id <= ACCOUNT_COUNT; id++) {
            bank.createAccount(id, INITIAL_BALANCE);
        }

        verifyBasicOperations(bank);

        long totalBefore = bank.totalBalance();
        int entriesBefore = log.snapshot().size();
        int successful = runTransfers(bank);
        int attempts = WORKER_COUNT * TRANSFERS_PER_WORKER;
        long totalAfter = bank.totalBalance();

        if (totalBefore != totalAfter) {
            throw new IllegalStateException("Переводы изменили общую сумму");
        }

        for (int id = 1; id <= ACCOUNT_COUNT; id++) {
            if (bank.balance(id) < 0) {
                throw new IllegalStateException("Отрицательный баланс счёта " + id);
            }
        }

        List<TransactionLog.Entry> entries = log.snapshot();
        if (entries.size() != entriesBefore + attempts) {
            throw new IllegalStateException("В журнале пропущены операции");
        }

        long loggedSuccesses = 0;
        for (int i = entriesBefore; i < entries.size(); i++) {
            TransactionLog.Entry entry = entries.get(i);
            if (entry.operation() != TransactionLog.Operation.TRANSFER) {
                throw new IllegalStateException("Во время нагрузки журнал должен содержать только переводы");
            }
            if (entry.status() == TransactionLog.Status.SUCCESS) {
                loggedSuccesses++;
            }
        }

        if (loggedSuccesses != successful) {
            throw new IllegalStateException("Статусы переводов в журнале не совпадают с результатами");
        }

        Path csv = Path.of("transactions.csv");
        log.writeCsv(csv);

        System.out.println("Потоков: " + WORKER_COUNT + ". Попыток перевода: " + attempts);
        System.out.println("Успешно: " + successful + ". Отклонено: " + (attempts - successful));
        System.out.println("Общая сумма до и после переводов: " + totalBefore + " и " + totalAfter);
        System.out.println("Проверки пройдены. Записей в журнале: " + entries.size() + ". Файл: " + csv);
    }

    private static void verifyBasicOperations(Bank bank) {
        if (bank.balance(1) != INITIAL_BALANCE) {
            throw new IllegalStateException("Ошибка начального баланса");
        }

        bank.deposit(1, 500);
        if (bank.balance(1) != INITIAL_BALANCE + 500) {
            throw new IllegalStateException("Ошибка пополнения");
        }

        if (!bank.withdraw(1, 500)) {
            throw new IllegalStateException("Снятие должно пройти");
        }
        if (bank.balance(1) != INITIAL_BALANCE) {
            throw new IllegalStateException("Ошибка снятия");
        }

        if (bank.withdraw(1, INITIAL_BALANCE + 1)) {
            throw new IllegalStateException("Снятие сверх баланса должно отклоняться");
        }
        if (bank.balance(1) != INITIAL_BALANCE) {
            throw new IllegalStateException("Отклоненное снятие изменило баланс");
        }

        if (!bank.transfer(1, 2, 200)) {
            throw new IllegalStateException("Перевод должен пройти");
        }
        if (bank.balance(1) != INITIAL_BALANCE - 200 || bank.balance(2) != INITIAL_BALANCE + 200) {
            throw new IllegalStateException("Перевод неверно изменил балансы");
        }

        if (bank.transfer(1, 2, INITIAL_BALANCE)) {
            throw new IllegalStateException("Перевод сверх баланса должен отклоняться");
        }
        if (bank.balance(1) != INITIAL_BALANCE - 200 || bank.balance(2) != INITIAL_BALANCE + 200) {
            throw new IllegalStateException("Отклоненный перевод изменил балансы");
        }
    }

    private static int runTransfers(Bank bank) throws InterruptedException, ExecutionException {
        ExecutorService pool = Executors.newFixedThreadPool(WORKER_COUNT);
        List<Future<Integer>> workers = new ArrayList<>();
        try {
            for (int i = 0; i < WORKER_COUNT; i++) {
                workers.add(pool.submit(() -> performRandomTransfers(bank)));
            }
            int successful = 0;
            for (Future<Integer> worker : workers) {
                successful += worker.get();
            }
            return successful;
        } finally {
            pool.shutdown();
        }
    }

    private static int performRandomTransfers(Bank bank) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int successful = 0;
        for (int i = 0; i < TRANSFERS_PER_WORKER; i++) {
            int from = random.nextInt(1, ACCOUNT_COUNT + 1);
            int to = from;
            while (to == from) {
                to = random.nextInt(1, ACCOUNT_COUNT + 1);
            }
            long amount = random.nextLong(1, MAX_TRANSFER + 1);
            if (bank.transfer(from, to, amount)) {
                successful++;
            }
        }
        return successful;
    }
}