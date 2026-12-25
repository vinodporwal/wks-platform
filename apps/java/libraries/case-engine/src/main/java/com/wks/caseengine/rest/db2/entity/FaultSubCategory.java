package com.wks.caseengine.rest.db2.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "fault_sub_category")
public class FaultSubCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(name = "fault_category_id")
    private Long faultCategoryId;
    
    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }
     
    public void setName(String name) {
        this.name = name;
     }

     public Long getFaultCategoryId() {
         return faultCategoryId;
     }
        
     public void setFaultCategoryId(Long faultCategoryId) {
         this.faultCategoryId = faultCategoryId;
    }
}