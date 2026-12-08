package com.cyberguard.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AnalysisDtos {
    private AnalysisDtos() {}

    public record EmailAnalysisRequest(String sender, String subject,
                                       @NotBlank @Size(max = 100_000) String body) {}

    public record UrlCheckRequest(@NotBlank @Size(max = 2048) String url) {}

    /** Un tour précédent de la conversation (pour le contexte de Gemini). */
    public record ChatTurn(@NotBlank @Pattern(regexp = "user|model") String role,
                           @NotBlank @Size(max = 6000) String text) {}

    public record ChatRequest(@NotBlank @Size(max = 2000) String message,
                              @Size(max = 20) java.util.List<@Valid ChatTurn> history) {}

    /**
     * @param engine « gemini » (IA générative Google) ou « local » (moteur à base de règles)
     * @param model  modèle Gemini utilisé, null pour le moteur local
     */
    public record ChatResponse(String reply, java.util.List<String> suggestions, String engine, String model) {
        public ChatResponse(String reply, java.util.List<String> suggestions) {
            this(reply, suggestions, "local", null);
        }
    }
}
