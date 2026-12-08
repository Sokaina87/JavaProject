package com.cyberguard.service;

import com.cyberguard.exception.ApiException;
import com.cyberguard.model.MitreTactic;
import com.cyberguard.model.MitreTechnique;
import com.cyberguard.repository.MitreTacticRepository;
import com.cyberguard.repository.MitreTechniqueRepository;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MitreService {

    private final MitreTacticRepository tactics;
    private final MitreTechniqueRepository techniques;

    public MitreService(MitreTacticRepository tactics, MitreTechniqueRepository techniques) {
        this.tactics = tactics;
        this.techniques = techniques;
    }

    /** Matrice : chaque tactique avec le nombre de techniques associées. */
    public List<Map<String, Object>> tactics() {
        List<Map<String, Object>> res = new ArrayList<>();
        for (MitreTactic t : tactics.findAllByOrderByOrderIndexAsc()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("nameFr", t.getNameFr());
            m.put("description", t.getDescription());
            m.put("techniqueCount", techniques.findByTactic(t.getId()).size());
            m.put("url", "https://attack.mitre.org/tactics/" + t.getId() + "/");
            res.add(m);
        }
        return res;
    }

    public List<MitreTechnique> techniquesByTactic(String tacticId) {
        if (!tactics.existsById(tacticId)) throw ApiException.notFound("Tactique introuvable");
        return techniques.findByTactic(tacticId);
    }

    public List<MitreTechnique> search(String q) {
        if (q == null || q.isBlank()) return techniques.findAll(org.springframework.data.domain.Sort.by("id"));
        return techniques.search(q.trim());
    }

    public Map<String, Object> technique(String id) {
        MitreTechnique t = techniques.findById(id.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Technique " + id + " introuvable"));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("technique", t);
        res.put("tactics", tactics.findAllById(t.getTacticIds()));
        return res;
    }
}
