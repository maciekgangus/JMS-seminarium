package pl.demo.jms;

import pl.demo.jms.model.Notification;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * [JMS] Współdzielony magazyn wiadomości odebranych z kolejki JMS.
 * ConcurrentLinkedDeque jest bezpieczny do jednoczesnego zapisu (wątek JMS listener)
 * i odczytu (wątki HTTP Tomcata) bez jawnej synchronizacji.
 * Statyczna instancja zapewnia jeden egzemplarz na cały czas życia aplikacji.
 */
public class NotificationStore {

    // [JMS] Nazwa kolejki — musi być identyczna po stronie producenta (SendServlet)
    // i konsumenta (AppContextListener). Jedyne źródło prawdy w tej klasie.
    public static final String QUEUE_NAME = "notifications";

    // [JMS] Deque zamiast List — addFirst() dodaje na początek (newest-first),
    // pollLast() usuwa najstarszy element gdy przekraczamy limit 50.
    private static final ConcurrentLinkedDeque<Notification> store = new ConcurrentLinkedDeque<>();
    private static final int MAX_SIZE = 50;

    private NotificationStore() {}

    public static void add(Notification n) {
        store.addFirst(n);
        // [JMS] Przycinamy historię — interfejs pokazuje max 50 ostatnich wiadomości.
        // Uwaga: size() i pollLast() to dwie osobne operacje, więc przy równoległym
        // zapisie store może chwilowo przekroczyć MAX_SIZE o liczbę równoległych wątków.
        // Dla aplikacji demo to akceptowalne — ważniejsza jest prostota kodu.
        while (store.size() > MAX_SIZE) {
            store.pollLast();
        }
    }

    public static List<Notification> getAll() {
        // [JMS] Snapshot przez konstruktor ArrayList — iterator ConcurrentLinkedDeque
        // jest słabo-spójny (weakly consistent), nie rzuci ConcurrentModificationException.
        return new ArrayList<>(store);
    }

    // [JMS] size() na ConcurrentLinkedDeque jest O(n) — akceptowalne dla max 50 elementów.
    public static int count() {
        return store.size();
    }
}
