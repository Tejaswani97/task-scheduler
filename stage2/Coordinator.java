import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.*;

public class Coordinator {

    static final Map<Integer, Job> jobs = new LinkedHashMap<>();

    // Active workers and their last heartbeat timestamps
    static final Map<String, Long> workers = new LinkedHashMap<>();

    // Tracks workers that have registered at least once
    static final Set<String> registeredEver = new HashSet<>();

    static final int NEEDED = 3;
    static final long TIMEOUT = 5000;

    static boolean started = false;
    static int turn = 0;

    static synchronized void dispatch() {

        if (registeredEver.size() >= NEEDED) {
            started = true;
        }

        if (!started || workers.isEmpty()) return;

        List<String> active = new ArrayList<>(workers.keySet());

        for (Job j : jobs.values()) {

            if (j.status.equals("PENDING") && j.worker == null) {

                String worker = active.get(turn++ % active.size());

                j.worker = worker;

                System.out.println(
                    "job " + j.id + " assigned to " + worker
                );
            }
        }
    }

    static synchronized String handle(
        String path, Map<String, String> q
    ) {

        String id = q.get("id");

        if (path.equals("/register")) {

            registeredEver.add(id);
            workers.put(id, System.currentTimeMillis());

            System.out.println("registered " + id);

            dispatch();

        } else if (path.equals("/heartbeat")) {

            if (workers.containsKey(id)) {
                workers.put(id, System.currentTimeMillis());
            }

        } else if (path.equals("/next")) {

            if (!workers.containsKey(id)) return "";

            for (Job j : jobs.values()) {

                if (j.status.equals("PENDING")
                    && id.equals(j.worker)) {

                    j.status = "RUNNING";
                    j.started = System.currentTimeMillis();

                    System.out.println(
                        "job " + j.id + " RUNNING on " + id
                    );

                    return j.id + "," + j.millis;
                }
            }

            return "";

        } else if (path.equals("/done")) {

            Job j = jobs.get(Integer.parseInt(q.get("job")));

            if (j != null
                && j.status.equals("RUNNING")
                && id.equals(j.worker)) {

                j.status = "DONE";
                j.finished = System.currentTimeMillis();

                System.out.println("job " + j.id + " DONE");

                if (jobs.values().stream()
                    .allMatch(x -> x.status.equals("DONE"))) {

                    System.out.println("ALL JOBS DONE");
                }
            }
        }

        return "ok";
    }

    // Detect workers that stopped sending heartbeats
    static synchronized void checkWorkers() {

        long now = System.currentTimeMillis();

        Iterator<Map.Entry<String, Long>> it =
            workers.entrySet().iterator();

        List<String> failed = new ArrayList<>();

        while (it.hasNext()) {

            Map.Entry<String, Long> entry = it.next();

            if (now - entry.getValue() > TIMEOUT) {

                failed.add(entry.getKey());
                it.remove();
            }
        }

        for (String dead : failed) {

            System.out.println(
                "WORKER " + dead + " FAILED - heartbeat timeout"
            );

            for (Job j : jobs.values()) {

                if (dead.equals(j.worker)
                    && !j.status.equals("DONE")) {

                    System.out.println(
                        "recovering job " + j.id
                    );

                    j.status = "PENDING";
                    j.worker = null;
                    j.started = 0;
                }
            }
        }

        if (!failed.isEmpty()) {
            dispatch();
        }
    }

    static void serve(HttpExchange ex) {

        try {

            Map<String, String> q = new HashMap<>();

            String query = ex.getRequestURI().getQuery();

            if (query != null) {

                for (String pair : query.split("&")) {

                    String[] kv = pair.split("=", 2);

                    if (kv.length == 2) {
                        q.put(kv[0], kv[1]);
                    }
                }
            }

            byte[] out = handle(
                ex.getRequestURI().getPath(), q
            ).getBytes();

            ex.sendResponseHeaders(200, out.length);

            ex.getResponseBody().write(out);

        } catch (Exception e) {

            System.out.println("request failed: " + e);

        } finally {

            ex.close();
        }
    }

    public static void main(String[] args) throws Exception {

        long[] work = {
            6000, 1000, 1000,
            6000, 1000, 1000
        };

        for (int i = 0; i < work.length; i++) {

            jobs.put(i + 1, new Job(i + 1, work[i]));
        }

        HttpServer server = HttpServer.create(
            new InetSocketAddress("localhost", 8000), 0
        );

        server.createContext("/", Coordinator::serve);
        server.setExecutor(Executors.newCachedThreadPool());

        server.start();

        System.out.println(
            "coordinator on port 8000, "
            + jobs.size() + " jobs queued"
        );

        ScheduledExecutorService monitor =
            Executors.newSingleThreadScheduledExecutor();

        monitor.scheduleAtFixedRate(
            Coordinator::checkWorkers,
            1, 1, TimeUnit.SECONDS
        );
    }
}
