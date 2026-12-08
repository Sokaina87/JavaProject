package com.cyberguard.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "mitre_techniques")
public class MitreTechnique {
    /** Ex. T1566 */
    @Id
    private String id;
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String detection;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mitre_technique_tactics")
    @Column(name = "tactic_id")
    private List<String> tacticIds = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mitre_technique_platforms")
    @Column(name = "platform")
    private List<String> platforms = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mitre_technique_examples")
    @Column(name = "example", columnDefinition = "TEXT")
    private List<String> examples = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "mitre_technique_mitigations")
    @Column(name = "mitigation", columnDefinition = "TEXT")
    private List<String> mitigations = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getDetection() { return detection; }
    public void setDetection(String detection) { this.detection = detection; }
    public List<String> getTacticIds() { return tacticIds; }
    public void setTacticIds(List<String> tacticIds) { this.tacticIds = tacticIds; }
    public List<String> getPlatforms() { return platforms; }
    public void setPlatforms(List<String> platforms) { this.platforms = platforms; }
    public List<String> getExamples() { return examples; }
    public void setExamples(List<String> examples) { this.examples = examples; }
    public List<String> getMitigations() { return mitigations; }
    public void setMitigations(List<String> mitigations) { this.mitigations = mitigations; }
    public String getUrl() { return "https://attack.mitre.org/techniques/" + id + "/"; }
}
