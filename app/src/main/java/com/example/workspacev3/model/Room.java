
package com.example.workspacev3.model;

/**
 * Represents a meeting or seminar room stored in the local database.
 * Room instances are immutable to protect their state.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class Room {

    private final int id;
    private final String name;
    private final String type;
    private final int capacity;
    private final boolean active;

    public Room(
            int id,
            String name,
            String type,
            int capacity,
            boolean active
    ) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.capacity = capacity;
        this.active = active;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isSeminar() {
        return "SEMINAR".equals(type);
    }

    public boolean isMeeting() {
        return "MEETING".equals(type);
    }

    @Override
    public String toString() {
        return name;
    }
}
