package com.timetable.model;

import java.util.Map;

/**
 * Abstract base entity demonstrating Abstraction and Encapsulation.
 * All persisted domain models inherit common identity and audit timestamps.
 */
public abstract class BaseEntity {

    private long id;
    private String createdAt;
    private String updatedAt;

    protected BaseEntity() {
    }

    protected BaseEntity(long id, String createdAt, String updatedAt) {
        this.id = id;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * Converts this entity into an ordered map suitable for JSON serialization.
     */
    public abstract Map<String, Object> toMap();

    /**
     * Returns the logical domain entity type name.
     */
    public abstract String getEntityType();

    /**
     * Polymorphic summary representation that subclasses may override.
     */
    public String getSummary() {
        return getEntityType() + "#" + id;
    }
}
