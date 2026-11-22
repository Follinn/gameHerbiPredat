package ru.unik.oop.ecosystem.model;

import java.util.Objects;

/**
 * Существо на решётке: травоядное или хищник.
 *
 * <p>Существо хранит идентификатор, вид, позицию, энергию и возраст.
 * Энергия и возраст меняются только внутри {@link Simulation}; публично
 * доступны лишь методы чтения.</p>
 */
public final class Creature {

    private final int id;
    private final Species species;
    private Position position;
    private int energy;
    private int age;

    Creature(int id, Species species, Position position, int energy, int age) {
        this.id = id;
        this.species = Objects.requireNonNull(species, "species");
        this.position = Objects.requireNonNull(position, "position");
        this.energy = energy;
        this.age = age;
    }

    /**
     * @return уникальный идентификатор существа в пределах симуляции
     */
    public int id() {
        return id;
    }

    /**
     * @return вид существа
     */
    public Species species() {
        return species;
    }

    /**
     * @return текущая позиция на решётке
     */
    public Position position() {
        return position;
    }

    /**
     * @return текущий запас энергии
     */
    public int energy() {
        return energy;
    }

    /**
     * @return возраст в поколениях
     */
    public int age() {
        return age;
    }

    /**
     * @return {@code true}, если запас энергии положителен
     */
    public boolean isAlive() {
        return energy > 0;
    }

    void moveTo(Position target) {
        this.position = target;
    }

    void spendEnergy(int amount) {
        this.energy -= amount;
    }

    void gainEnergy(int amount, int cap) {
        this.energy = Math.min(cap, this.energy + amount);
    }

    void ageOneGeneration() {
        this.age++;
    }

    @Override
    public String toString() {
        return "#" + id + " " + species + " " + position + " energy=" + energy + " age=" + age;
    }
}
