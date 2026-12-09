package paypulse.util;

import paypulse.model.Transaction;
import java.util.LinkedList;

// Producer-Consumer ka shared buffer. wait()/notifyAll() yahin use hota hai (item 16).
public class TransactionQueue {
    private final LinkedList<Transaction> q = new LinkedList<>();
    private final int capacity;
    private boolean closed = false;

    public TransactionQueue(int capacity) { this.capacity = capacity; }

    // Producer: queue full ho toh wait karo
    public synchronized void put(Transaction t) throws InterruptedException {
        while (q.size() == capacity) {
            wait();                 // lock chhod ke so jao, jab tak koi notify na kare
        }
        q.add(t);
        notifyAll();                // consumer ko jagao
    }

    // Consumer: queue khaali ho toh wait karo. Band + khaali => null (matlab kaam khatam)
    public synchronized Transaction take() throws InterruptedException {
        while (q.isEmpty() && !closed) {
            wait();
        }
        if (q.isEmpty()) return null;
        Transaction t = q.removeFirst();
        notifyAll();                // producer ko jagao (jagah bani)
        return t;
    }

    // Producer jab saari transactions bhej chuka ho
    public synchronized void close() {
        closed = true;
        notifyAll();
    }
}
