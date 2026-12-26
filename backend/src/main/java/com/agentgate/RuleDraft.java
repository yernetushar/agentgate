package com.agentgate;

import jakarta.persistence.*;

@Entity
public class RuleDraft {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    public String name;
    @Column(columnDefinition = "text") public String prompt;
    @Column(columnDefinition = "text") public String specJson;
    @Column(columnDefinition = "text") public String dmnXml;
    @Column(columnDefinition = "text") public String explanation;
    public String status = "DRAFT";
    public String createdBy;
    public Boolean tested;
}
