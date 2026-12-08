package com.cyberguard.model;

import jakarta.persistence.*;

@Entity
@Table(name = "mitre_tactics")
public class MitreTactic {
    /** Ex. TA0001 */
    @Id
    private String id;
    private String name;
    private String nameFr;
    @Column(columnDefinition = "TEXT")
    private String description;
    private int orderIndex;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNameFr() { return nameFr; }
    public void setNameFr(String nameFr) { this.nameFr = nameFr; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }
}
