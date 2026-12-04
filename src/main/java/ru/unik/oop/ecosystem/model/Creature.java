package ru.unik.oop.ecosystem.model;

/**
 * Существо на решётке: вид, позиция, энергия и возраст.
 *
 * <p>Поля меняются только из {@link Simulation}; снаружи доступны чтение
 * и неизменяемые производные объекты.</p>
 */
public final class Creature {

    private final int id;
    private final Species species;
    private Position position;
    private int energy;
    private int age;

    Creature(int id, Species species, Position position, int energy, int age) {
        this.id = id;
        this.species = species;
        this.position = position;
        this.energy = energy;
        this.age = age;
    }

    /**
     * @return номер существа в пределах симуляции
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
     * @return текущая клетка
     */
    public Position position() {
        return position;
    }

    /**
     * @return запас энергии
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

    void moveTo(Position target) {
        this.position = target;
    }

    void addEnergy(int amount) {
        this.energy += amount;
    }

    void gainEnergy(int amount, int limit) {
        this.energy = Math.min(limit, this.energy + amount);
    }

    void spendEnergy(int amount) {
        this.energy -= amount;
    }

    void growOlder() {
        this.age++;
    }

    @Override
    public String toString() {
        return "#" + id + " " + species.title() + " " + position
                + " энергия " + energy + " возраст " + age;
    }
}
