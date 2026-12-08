package com.cyberguard.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;

/**
 * Client minimal de l'API Google Gemini (endpoint REST {@code models/{model}:generateContent}).
 *
 * <p>La clé est lue dans la variable d'environnement {@code GEMINI_API_KEY}. Sans clé, le client est
 * désactivé et le chatbot utilise son moteur local à base de règles.</p>
 */
@Service
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    /** Un tour de conversation : role = "user" ou "model". */
    public record Turn(String role, String text) {}

    private final String apiKey;
    private final String model;
    private final List<String> fallbackModels;
    private final int maxOutputTokens;
    private final double temperature;
    private final RestClient http;

    public GeminiClient(@Value("${app.gemini.api-key:}") String apiKey,
                        @Value("${app.gemini.model:gemini-flash-latest}") String model,
                        @Value("${app.gemini.fallback-models:gemini-flash-lite-latest,gemini-3.7-flash}") List<String> fallbackModels,
                        @Value("${app.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
                        @Value("${app.gemini.timeout-seconds:12}") int timeoutSeconds,
                        @Value("${app.gemini.max-output-tokens:1024}") int maxOutputTokens,
                        @Value("${app.gemini.temperature:0.4}") double temperature) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.fallbackModels = fallbackModels == null ? List.of() : fallbackModels.stream().map(String::trim).toList();
        this.maxOutputTokens = maxOutputTokens;
        this.temperature = temperature;
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.http = RestClient.builder().requestFactory(factory).baseUrl(baseUrl).build();
        if (isEnabled()) log.info("Chatbot : Google Gemini activé (modèle {})", model);
        else log.info("Chatbot : GEMINI_API_KEY absente, moteur local à base de règles utilisé");
    }

    public boolean isEnabled() {
        return !apiKey.isEmpty();
    }

    public String model() {
        return model;
    }

    /** Réponse générée et modèle qui l'a réellement produite. */
    public record Reply(String text, String model) {}

    /**
     * Génère une réponse en essayant le modèle principal puis les modèles de secours.
     * Une surcharge passagère (429/500/503) déclenche un nouvel essai puis le modèle suivant ;
     * une erreur de clé (400/401/403) arrête tout. Renvoie {@link Optional#empty()} si rien n'a abouti,
     * pour permettre au chatbot de basculer sur son moteur local.
     */
    public Optional<Reply> generate(String systemInstruction, List<Turn> history, String message) {
        if (!isEnabled()) return Optional.empty();
        Map<String, Object> body = buildBody(systemInstruction, history, message);

        List<String> candidates = new ArrayList<>();
        candidates.add(model);
        fallbackModels.stream().filter(m -> !m.isBlank() && !candidates.contains(m)).forEach(candidates::add);

        for (int i = 0; i < candidates.size(); i++) {
            String m = candidates.get(i);
            int attempts = i == 0 ? 2 : 1;               // un nouvel essai sur le modèle principal
            for (int a = 1; a <= attempts; a++) {
                Attempt r = call(m, body);
                if (r.text() != null) {
                    if (i > 0) log.info("Gemini : réponse obtenue avec le modèle de secours {}", m);
                    return Optional.of(new Reply(r.text(), m));
                }
                if (r.fatal()) return Optional.empty();  // clé invalide, requête refusée…
                if (!r.retryable()) break;               // modèle introuvable, réponse bloquée → modèle suivant
                if (a < attempts) sleep(900);
            }
        }
        return Optional.empty();
    }

    private record Attempt(String text, boolean retryable, boolean fatal) {}

    private Map<String, Object> buildBody(String systemInstruction, List<Turn> history, String message) {

        List<Map<String, Object>> contents = new ArrayList<>();
        for (Turn t : history) {
            contents.add(Map.of("role", "model".equals(t.role()) ? "model" : "user",
                    "parts", List.of(Map.of("text", t.text()))));
        }
        contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", message))));

        return Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))),
                "contents", contents,
                "generationConfig", Map.of("temperature", temperature, "maxOutputTokens", maxOutputTokens));
    }

    private Attempt call(String modelName, Map<String, Object> body) {
        try {
            JsonNode res = http.post()
                    .uri("/models/{model}:generateContent", modelName)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (res == null) return new Attempt(null, true, false);

            JsonNode candidate = res.path("candidates").path(0);
            StringBuilder text = new StringBuilder();
            for (JsonNode part : candidate.path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false)) text.append(part.path("text").asText(""));
            }
            if (text.isEmpty()) {
                log.warn("Gemini ({}) : réponse vide (finishReason={}, blockReason={})", modelName,
                        candidate.path("finishReason").asText("?"), res.path("promptFeedback").path("blockReason").asText("-"));
                return new Attempt(null, false, false);
            }
            return new Attempt(text.toString().trim(), false, false);
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            // Ne jamais journaliser la clé : seuls le statut et le message d'erreur de l'API sont tracés
            log.warn("Gemini ({}) : erreur HTTP {} — {}", modelName, code, abbreviate(e.getResponseBodyAsString()));
            boolean keyProblem = code == 400 || code == 401 || code == 403;
            boolean overloaded = code == 429 || code >= 500;
            return new Attempt(null, overloaded, keyProblem);
        } catch (Exception e) {
            // Délai dépassé ou erreur réseau : inutile de réessayer le même modèle, on passe au suivant
            log.warn("Gemini ({}) indisponible : {}", modelName, e.getMessage());
            return new Attempt(null, false, false);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String abbreviate(String s) {
        if (s == null) return "";
        String flat = s.replaceAll("\\s+", " ");
        return flat.length() > 300 ? flat.substring(0, 300) + "…" : flat;
    }
}
