package com.cyberguard.controller;

import com.cyberguard.model.MitreTechnique;
import com.cyberguard.service.MitreService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mitre")
public class MitreController {
    private final MitreService service;

    public MitreController(MitreService service) {
        this.service = service;
    }

    @GetMapping("/tactics")
    public List<Map<String, Object>> tactics() {
        return service.tactics();
    }

    @GetMapping("/tactics/{id}/techniques")
    public List<MitreTechnique> techniquesByTactic(@PathVariable String id) {
        return service.techniquesByTactic(id);
    }

    @GetMapping("/techniques")
    public List<MitreTechnique> search(@RequestParam(required = false) String q) {
        return service.search(q);
    }

    @GetMapping("/techniques/{id}")
    public Map<String, Object> technique(@PathVariable String id) {
        return service.technique(id);
    }
}
