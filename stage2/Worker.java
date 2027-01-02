import java.net.URI;
import java.net.http.*;
import java.util.concurrent.*;

public class Worker {

    static final HttpClient http = HttpClient.newHttpClient();

    static String call(String url) throws Exception {

        HttpRequest req = HttpRequest.newBuilder(
            URI.create(url)
        ).build();

        return http.send(
            req,
            HttpResponse.BodyHandlers.ofString()
        ).body();
    }

    static void run(String id, int port) {

        String base = "http://localhost:" + port;

        try {

            // Register worker
            call(base + "/register?id=" + id);

            System.out.println(id + " registered");

            // Independent heartbeat thread
            ScheduledExecutorService heartbeat =
                Executors.newSingleThreadScheduledExecutor();

            heartbeat.scheduleAtFixedRate(() -> {

                try {
                    call(base + "/heartbeat?id=" + id);

                } catch (Exception e) {
                    System.out.println(
                        id + " heartbeat failed"
                    );
                }

            }, 0, 1, TimeUnit.SECONDS);

            // Main job execution loop
            while (true) {

                String reply = call(
                    base + "/next?id=" + id
                );

                if (reply.isEmpty()) {

                    Thread.sleep(200);
                    continue;
                }

                String[] p = reply.split(",");

                int jobId = Integer.parseInt(p[0]);
                long millis = Long.parseLong(p[1]);

                System.out.println(
                    id + " running job " + jobId
                );

                Thread.sleep(millis);

                call(
                    base + "/done?id=" + id
                    + "&job=" + jobId
                );

                System.out.println(
                    id + " finished job " + jobId
                );
            }

        } catch (Exception e) {

            System.out.println(
                id + " stopped: " + e.getMessage()
            );
        }
    }

    public static void main(String[] args) {

        if (args.length < 1) {
            System.out.println(
                "Usage: java Worker <workerId>"
            );
            return;
        }

        run(args[0], 8000);
    }
}
