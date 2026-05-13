package pl.demo.jms;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * [JMS] EventsServlet eksponuje zawartość NotificationStore przez HTTP.
 * Jest to "czytnik" po stronie konsumenta — nie ma tu żadnego kodu JMS.
 * Wiadomości trafiły do store przez onMessage() w osobnym wątku — my tylko je odczytujemy.
 */
@WebServlet("/events")
public class EventsServlet extends HttpServlet {

    private static final ObjectMapper mapper = new ObjectMapper();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        // [JMS] Odczyt z ConcurrentLinkedDeque jest bezpieczny bez synchronizacji —
        // getAll() zwraca snapshot (nową ArrayList) więc HTTP-wątki nie blokują wątku JMS listenera.
        mapper.writeValue(resp.getWriter(), NotificationStore.getAll());
    }
}
