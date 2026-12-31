package com.payroll.integration;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class PayrollSystemClient {

    private static final int MAX_ATTEMPTS = 3;

    public record Outcome(boolean success, String reference, String error) {
    }

    private final RestClient restClient;

    public PayrollSystemClient(@Value("${payroll.external.base-url}") String baseUrl) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public Outcome send(PayrollTransferRequest request) {
        String lastError = "inconnue";
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                PayrollTransferResponse response = restClient.post()
                        .uri("/reception-dossier")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(PayrollTransferResponse.class);
                if (response != null && "ACCEPTE".equals(response.statut())) {
                    return new Outcome(true, response.referenceExterne(), null);
                }
                // Refus métier : inutile de réessayer
                return new Outcome(false, null,
                        "Dossier refusé par le système de paie : " + (response == null ? "réponse vide" : response.statut()));
            } catch (RestClientException e) {
                lastError = e.getMessage();
            }
            if (attempt < MAX_ATTEMPTS) {
                try {
                    Thread.sleep(attempt * 500L); // 0,5 s puis 1 s
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return new Outcome(false, null, "Transfert interrompu");
                }
            }
        }
        return new Outcome(false, null, lastError + " (après " + MAX_ATTEMPTS + " tentatives)");
    }
}