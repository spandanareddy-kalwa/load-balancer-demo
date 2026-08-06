import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class JavaLoadBalancer {
    private static List<String> backends = new ArrayList<>();
    private static String algorithm = "ROUND_ROBIN";
    private static final AtomicInteger index = new AtomicInteger(0);

    public static void main(String[] args) throws Exception {
        loadConfig();

        HttpServer server = HttpServer.create(new InetSocketAddress(80), 0);
        server.createContext("/", new ProxyHandler());
        server.setExecutor(null);
        System.out.println("Java Load Balancer running on port 80 using algorithm: " + algorithm);
        server.start();
    }

    private static void loadConfig() throws IOException {
        Properties prop = new Properties();
        try (InputStream input = new FileInputStream("config.properties")) {
            prop.load(input);
            algorithm = prop.getProperty("algorithm", "ROUND_ROBIN");
            String backendsStr = prop.getProperty("backends", "");
            backends = Arrays.asList(backendsStr.split(","));
        }
    }

    private static synchronized String getNextBackend() {
        if (backends.isEmpty()) return null;
        if ("RANDOM".equalsIgnoreCase(algorithm)) {
            int randomIndex = new Random().nextInt(backends.size());
            return backends.get(randomIndex);
        } else {
            int idx = Math.abs(index.getAndIncrement() % backends.size());
            return backends.get(idx);
        }
    }

    static class ProxyHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String backend = getNextBackend();
            if (backend == null) {
                String response = "No backend available";
                exchange.sendResponseHeaders(500, response.length());
                OutputStream os = exchange.getResponseBody();
                os.write(response.getBytes());
                os.close();
                return;
            }

            URL url = new URL(backend + exchange.getRequestURI());
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(exchange.getRequestMethod());

            try (InputStream in = conn.getInputStream();
                 OutputStream out = exchange.getResponseBody()) {
                byte[] responseBytes = in.readAllBytes();
                exchange.sendResponseHeaders(conn.getResponseCode(), responseBytes.length);
                out.write(responseBytes);
            } catch (Exception e) {
                String err = "Backend connection failed";
                exchange.sendResponseHeaders(502, err.length());
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(err.getBytes());
                }
            }
        }
    }
}