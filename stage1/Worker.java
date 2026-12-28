import java.net.URI;
import java.net.http.*;

public class Worker {
    static final HttpClient http = HttpClient.newHttpClient();

    static String call(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).build();
        return http.send(req, HttpResponse.BodyHandlers.ofString()).body();
    }

    static void run(String id, int port) {
        String base = "http://localhost:" + port;
        try {
            call(base + "/register?id=" + id);
            System.out.println(id + " registered");
            while (true) {
                String reply = call(base + "/next?id=" + id);   // "jobId,millis" or ""
                if (reply.isEmpty()) { Thread.sleep(200); continue; }
                String[] p = reply.split(",");
                System.out.println(id + " running job " + p[0]);
                Thread.sleep(Long.parseLong(p[1]));
                call(base + "/done?id=" + id + "&job=" + p[0]);
                System.out.println(id + " finished job " + p[0]);
            }
        } catch (Exception e) {
            System.out.println(id + " stopped: cannot reach coordinator");
        }
    }

    public static void main(String[] args) {
        run(args[0], 8000);
    }
}
