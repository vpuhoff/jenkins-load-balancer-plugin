package io.jenkins.plugins.loadbalancer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class JenkinsMaster {
    private final String url;
    private final String credentials;
    private int currentLoad;

    public JenkinsMaster(String url, String credentials) {
        this.url = url;
        this.credentials = credentials;
        this.currentLoad = 0;
    }

    public String getUrl() {
        return url;
    }

    public String getEncodedCredentials() {
        return credentials;
    }

    public boolean isAvailable() {
        try {
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url + "/api/json"))
                .GET()
                .build();
            
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    public int getCurrentLoad() {
        return currentLoad;
    }

    public void updateLoad(int load) {
        this.currentLoad = load;
    }
}

