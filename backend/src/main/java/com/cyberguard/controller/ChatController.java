package com.cyberguard.controller;

import com.cyberguard.dto.AnalysisDtos.ChatRequest;
import com.cyberguard.dto.AnalysisDtos.ChatResponse;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.ChatbotService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatbotService chatbot;
    private final CurrentUser current;

    public ChatController(ChatbotService chatbot, CurrentUser current) {
        this.chatbot = chatbot;
        this.current = current;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest req) {
        return chatbot.answer(req.message(), current.get(), req.history());
    }

    /** Moteur actif : « gemini » (avec le modèle) ou « local ». */
    @GetMapping("/status")
    public java.util.Map<String, Object> status() {
        return chatbot.status();
    }
}
