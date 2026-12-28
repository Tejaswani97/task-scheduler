import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.*;

public class Coordinator {
    static final Map<Integer, Job> jobs = new LinkedHashMap<>();

    static synchronized String handle(String path, Map<String, String> q) {
        String id = q.get("id");
        if (path.equals("/register")) {
            System.out.println("registered " + id);
        } else if (path.equals("/next")) {
            for (Job j : jobs.values()) {
                if (j.status.equals("PENDING")) {
                    j.status = "RUNNING";
                    j.worker = id;
                    System.out.println("job " + j.id + " RUNNING on " + id);
                    return j.id + "," + j.millis;
                }
            }
            return "";
        } else if (path.equals("/done")) {
            Job j = jobs.get(Integer.parseInt(q.get("job")));
            j.status = "DONE";
            System.out.println("job " + j.id + " DONE");
            if (jobs.values().stream().allMatch(x -> x.status.equals("DONE")))
                System.out.println("ALL JOBS DONE");
        }
        return "ok";
    }

    static void serve(HttpExchange ex) {
        try {
            Map<String, String> q = new HashMap<>();
            String query = ex.getRequestURI().getQuery();
            if (query != null)
                for (String pair : query.split("&")) {
                    String[] kv = pair.split("=");
                    q.put(kv[0], kv[1]);
                }
            byte[] out = handle(ex.getRequestURI().getPath(), q).getBytes();
            ex.sendResponseHeaders(200, out.length == 0 ? -1 : out.length);
            if (out.length > 0) ex.getResponseBody().write(out);
        } catch (Exception e) {
            System.out.println("request failed: " + e);
        } finally {
            ex.close();
        }
    }

    public static void main(String[] args) throws Exception {
        long[] work = {2000, 1000, 1000};
        for (int i = 0; i < work.length; i++) jobs.put(i + 1, new Job(i + 1, work[i]));
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 8000), 0);
        server.createContext("/", Coordinator::serve);
        server.start();
        System.out.println("coordinator on port 8000, " + jobs.size() + " jobs queued");
    }
}
