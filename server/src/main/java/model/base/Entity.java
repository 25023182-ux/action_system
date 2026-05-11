package model.base;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Abstract class cha cho táº¥t cáº£ entity.
 * Ãp dá»¥ng Encapsulation vÃ  Abstraction.
 */
public abstract class Entity implements Identifiable {

    private final String id;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected Entity() {
        this.id        = UUID.randomUUID().toString();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    protected Entity(String id) {
        this.id        = id;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @Override
    public String getId() { return id; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    protected void touch() { this.updatedAt = LocalDateTime.now(); }

    /** Template method â€“ má»—i entity tá»± mÃ´ táº£ thÃ´ng tin cá»§a mÃ¬nh. */
    public abstract String printInfo();
}
